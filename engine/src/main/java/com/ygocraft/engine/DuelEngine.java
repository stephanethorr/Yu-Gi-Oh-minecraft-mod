package com.ygocraft.engine;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardRepository;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellSpeed;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.DuelState;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.concurrent.SynchronousQueue;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Moteur de duel : machine à états pas-à-pas, sans thread ni attente bloquante.
 *
 * <pre>
 *   engine.start(deckA, deckB, firstPlayer);
 *   PendingDecision d = engine.pendingDecision();   // qui doit agir, et ce qui est activable
 *   SubmitResult r = engine.submit(player, action);  // valide → mute → événements
 * </pre>
 *
 * Priorité et chaîne : après chaque activation, l'adversaire de l'activateur reçoit la priorité.
 * Quand les deux joueurs passent consécutivement, la chaîne se résout en LIFO. Après une
 * Invocation (Normale/Sacrifice/Flip) ou une déclaration d'attaque, une fenêtre de réponse est
 * ouverte pour l'adversaire (ex. Trap Hole).
 *
 * <p>Non thread-safe : un duel = un seul thread à la fois (le thread serveur Minecraft).</p>
 */
public final class DuelEngine {
    // clés d'erreur (traduites côté client)
    public static final String E_NOT_YOUR_TURN = "ygocraft.duel.error.not_your_turn";
    public static final String E_NO_PRIORITY = "ygocraft.duel.error.no_priority";
    public static final String E_WRONG_PHASE = "ygocraft.duel.error.wrong_phase";
    public static final String E_CHAIN_OPEN = "ygocraft.duel.error.chain_open";
    public static final String E_INVALID_CARD = "ygocraft.duel.error.invalid_card";
    public static final String E_SPELL_TRAPS_LOCKED = "ygocraft.duel.error.spell_traps_locked";
    public static final String E_SUMMON_FORBIDDEN = "ygocraft.duel.error.summon_forbidden";
    public static final String E_PROHIBITED = "ygocraft.duel.error.prohibited";
    public static final String E_HAND_TAX = "ygocraft.duel.error.hand_tax";
    public static final String E_ALREADY_SUMMONED = "ygocraft.duel.error.already_normal_summoned";
    public static final String E_TRIBUTES = "ygocraft.duel.error.wrong_tributes";
    public static final String E_NO_ZONE = "ygocraft.duel.error.no_free_zone";
    public static final String E_CANNOT_ACTIVATE = "ygocraft.duel.error.cannot_activate";
    public static final String E_BAD_TARGETS = "ygocraft.duel.error.bad_targets";
    public static final String E_CANNOT_ATTACK = "ygocraft.duel.error.cannot_attack";
    public static final String E_DUEL_OVER = "ygocraft.duel.error.duel_over";

    private record PendingTrigger(int uid, String key, int player) {}

    private final CardRepository cards;
    private final CardScriptRegistry scripts;
    private final DuelConfig config;
    private final DuelState state;
    private final SplittableRandom rng;

    private final List<DuelEvent> events = new ArrayList<>();
    private final java.util.TreeSet<Integer> stepBreaks = new java.util.TreeSet<>();   // « A, then B » : indices (dans events) où commence l'étape suivante
    private int triggerScan;                                          // événements déjà examinés par collectTriggers
    private List<DuelEvent> recentEvents = List.of();
    private String responseWindow;            // null = pas de fenêtre ouverte
    private int windowPassesNeeded = 1;       // 2 = fenêtre de phase : les DEUX joueurs doivent passer
    private int mirroredAttack = -1;          // Mirror Gate : n° de l'attaque dont les contrôles sont échangés
    private int[] pendingAttack;              // {attackerUid, targetUid, nombre de monstres adverses à la déclaration}
    private int replayAttacker = -1;          // monstre autorisé à redéclarer son attaque (rejeu)
    private int discardPending = -1;          // joueur qui doit défausser (limite de main), -1 = aucun

    /** Où reprendre le déroulement du tour quand la fenêtre de réponse courante se ferme. */
    private enum Flow { NONE, PRE_DRAW, DRAW, STANDBY, BATTLE_START, ATTACK, DAMAGE_START, DAMAGE_CALC, DAMAGE_DESTROY, DAMAGE_END, BATTLE_END, END_PHASE }
    private Flow flow = Flow.NONE;

    public static final int HAND_LIMIT = 6;
    public static final String E_DISCARD = "ygocraft.duel.error.discard";
    public static final String E_BAD_SELECTION = "ygocraft.duel.error.bad_selection";
    public static final String E_MATERIALS = "ygocraft.duel.error.materials";
    public static final String E_PENDULUM_SCALES = "ygocraft.duel.error.pendulum_scales";
    private final Deque<PendingTrigger> pendingTriggers = new ArrayDeque<>();
    /** Déclencheurs retenus tant que l'Invocation peut encore être annulée (Solemn Judgment contre Junk Warrior). */
    private final List<PendingTrigger> heldTriggers = new ArrayList<>();
    private final Map<PendingTrigger, Integer> summonTriggers = new HashMap<>();  // déclenché par l'Invocation de ce monstre (uid)
    private final Set<Integer> negatedSummons = new HashSet<>();
    private final Map<Integer, Integer> banishOnLeave = new HashMap<>();            // uid → incarnation
    private final List<Object[]> pendulumEffects = new ArrayList<>();                // {tour, joueur, carte en zone Pendule}
    private final Map<String, Integer> firstShieldUsed = new HashMap<>();           // source:monstre:incarnation → tour
    private final Map<Integer, Integer> bottomOnLeave = new HashMap<>();            // … au-dessous du Deck en partant
    private final Map<Integer, Integer> banishOnDestroy = new HashMap<>();
    private final Map<Integer, Integer> deckBottomOnLeave = new HashMap<>();      // uid → incarnation (Zefraxi)
    private final Map<Integer, Object[]> synchroOnlyFor = new HashMap<>();   // uid → {incarnation, archétype}
    private final Map<Integer, Object[]> synchroOthersMustBe = new HashMap<>();   // uid → {incarnation, archétype} (Steam the Cloak)
    private final Map<Integer, Integer> noSynchroMaterial = new HashMap<>();
    private final Map<Integer, Object[]> xyzOnlyFor = new HashMap<>();   // uid -> {incarnation, Predicate<CardData> du seul Xyz permis}
    private final Map<Integer, int[]> banishTurns = new HashMap<>();     // uid -> {incarnation, tour du bannissement} (Angel of Zera)
    private final Map<Integer, int[]> targetingLocks = new HashMap<>();             // uid attaquant → {incarnation, tour} (Force Resonator)
    private int mutedPlayer = -1;                                                  // n'active rien jusqu'à l'état libre (Kogarashi)
    /** Dernier ajout du Deck à la main par un effet : uid → {incarnation, carte de l'effet}. */
    private final Map<Integer, Object[]> addedFromDeck = new HashMap<>();
    /** uid → incarnation et règles que les Matériels ont données à ce Synchro (Yang Zing) ; perdues face verso. */
    private final Map<Integer, Map.Entry<Integer, java.util.EnumSet<EffectParts.RestrictionKind>>> materialRules = new HashMap<>();
    private final Map<Integer, Integer> normalOrSpecialTurn = new HashMap<>();       // uid → tour (hors Flip)
    private final Map<Integer, Integer> synchroPiercing = new HashMap<>();           // uid → incarnation (Needle Soldier)
    private final Map<Integer, int[]> synchroGuards = new HashMap<>();              // uid → {incarnation, tour d'utilisation, perte d'ATK/DEF}
    private final Map<Integer, int[]> lentMaterials = new HashMap<>();             // uid → {incarnation, tour, joueur} (Synchro Material)
    private int deckToHandLockTurn = -1;                                          // Droll & Lock Bird
    private final int[] effectDrawLockTurn = {-1, -1};                              // Igknight Reload
    private final Map<Integer, Integer> destroyerKinds = new HashMap<>();         // uid détruit → nature de l'effet (DESTROYER_*)
    private final List<Object[]> guardPenalties = new ArrayList<>();                 // {monstre, perte} à la fin du Damage Step
    private final int[] noSynchroTurn = {-1, -1}, synchroDoneTurn = {-1, -1};
    private final Map<Integer, List<int[]>> synchroMaterials = new HashMap<>();   // uid du Synchro → {uid, incarnation au Cimetière}
    private final Map<Integer, Integer> synchroSummoned = new HashMap<>();        // uid du Synchro → incarnation sur le Terrain
    private final Set<String> synchroKills = new HashSet<>();                     // « tour:joueur » (Greed Grado)
    private final Map<Integer, int[]> effectDestroyed = new HashMap<>();          // uid → {incarnation, tour} (Emergency Assistance)
    private final Object[] extraNamed = new Object[2];                            // {tour, filtre} (Swap Frog)
    private final int[] extraTributeGranted = {-1, -1}, extraTributeSpent = {-1, -1};   // Card Advance : tour
    private final Set<String> defenseKills = new HashSet<>();                     // « tour:joueur » (Lineage of Destruction)
    private final Map<Integer, int[]> equipBonus = new HashMap<>();   // equipUid → {monsterUid, atk, def}
    /** « ATK/DEF devient N ce tour » : ce qui s'appliquait déjà (modifications {@code mods}, auras {@code sources}) ne compte plus. */
    private record FinalStat(int incarnation, int turn, int value, int permanent, Set<Object> mods, Set<List<Integer>> sources) {}
    private final Map<Integer, FinalStat> finalAtk = new HashMap<>(), finalDef = new HashMap<>();
    private final Map<Integer, FinalStat> damageStepDefFinals = new HashMap<>();
    private int[] battleShield;       // Dystopia : {uid, incarnation, attackSerial}
    private final Map<Integer, FinalStat> damageStepFinals = new HashMap<>();   // « ATK devient N jusqu'à la fin de la Damage Step »
    private final Map<Integer, Integer> unionState = new HashMap<>();  // Union équipée par son effet : uid → incarnation
    private boolean endPhaseNow;                                       // Neko Mane King : fin de la chaîne → End Phase
    private final List<int[]> banishWithSource = new ArrayList<>();   // Norden : {source, incarnation, monstre, incarnation}
    private boolean endMainNow;                                        // Grand Horn of Heaven : la Main Phase finit
    private final Map<Integer, int[]> extraAttacks = new HashMap<>();  // Combination Attack : uid → {incarnation, tour, attaques en plus}
    private final Set<String> softOptUsed = new HashSet<>();
    private final Set<String> hardOptUsed = new HashSet<>();
    private final Set<String> lockedNames = new HashSet<>();           // « joueur:nom » interdits d'activation ce tour
    private final Set<String> duelLockedNames = new HashSet<>();       // idem jusqu'à la fin du Duel (Armageddon Designator)
    private final int[] deckSummonTurn = {-1, -1};                     // dernier tour d'Invocation Spéciale depuis le Deck / l'Extra Deck
    private final Set<String> normalSummonTriggers = new HashSet<>();  // « uid:effet » déclenchés par une Invocation Normale
    private final Set<Integer> normalSummonLinks = new HashSet<>();    // maillons de ces effets
    private final Set<String> specialSummonTriggers = new HashSet<>(); // « uid:effet » déclenchés par une Invocation Spéciale (Swallow Flip)
    private final Set<Integer> specialSummonLinks = new HashSet<>();
    private int[] negatedAttacker;   // {uid, incarnation} de la dernière attaque annulée (Double or Nothing!)
    /** uid → {incarnation, bonus de Niveau effacés par un « devient Niveau N » ({@code EffectContext#setLevelErasingPrior})}. */
    private final Map<Integer, Object[]> levelErased = new HashMap<>();
    private final Map<Integer, int[]> levelLoss = new HashMap<>();     // uid → {incarnation, Niveaux perdus} (Descending Lost Star)
    private final Set<Integer> doubledDamageLinks = new HashSet<>();   // dommages renvoyés ET doublés (Crimson Fire)
    private int protectedBattle = -1;                                  // attaque dont les monstres ne sont pas détruits (Fake Explosion)
    private final List<Object[]> afterCalculation = new ArrayList<>(); // {attaque, source, contrôleur, effet}
    /** Valeur de {@code lingering} au-delà de laquelle la carte ne s'use pas toute seule (seul son script la retire). */
    private static final int SCRIPT_HELD = 1_000_000;
    private final Map<Integer, Integer> lingering = new HashMap<>();   // uid → tours adverses restants (Swords…)
    private final List<Object[]> controlReturns = new ArrayList<>();    // {carte, incarnation, ancien contrôleur} : fin du tour
    private final List<Object[]> battleControlReturns = new ArrayList<>();   // idem, fin de la Battle Phase
    private final int[][] keptKind = {{-1, -1}, {-1, -1}};              // [OnePerPlayer][joueur] : Type / Attribut gardé (-1 = aucun)
    private PendingDecision.SelectCards warlordQuestion;                 // question « quel Type / Attribut gardez-vous ? » en attente
    private OnePerPlayer warlordQuestionRule;
    private PendingDecision.SelectCards brainwashQuestion;               // Remove Brainwashing : monstres rendus envoyés au Cimetière
    private final Map<Integer, int[]> brainwashClaims = new HashMap<>(); // Remove Brainwashing : uid → {incarnation, contrôleur repris}
    private final Map<String, int[]> cardCounters = new HashMap<>();     // "uid:clé" → {incarnation, valeur}
    private final Map<Integer, Integer> trapShields = new HashMap<>();   // n° de maillon → joueur dont les Pièges sont protégés
    private final Map<Integer, String> tributeOnlyFor = new HashMap<>();       // Jetons : Sacrifice réservé à un archétype
    private final Map<Integer, Integer> damageAbsorbs = new HashMap<>();       // n° de maillon → joueur qui récupère les dommages en LP
    private final Map<Integer, Integer> damageRedirects = new HashMap<>(); // n° de maillon → joueur dont les dommages vont à l'adversaire (Barrel)
    private final Map<Integer, Integer> damageNegations = new HashMap<>(); // n° de maillon → joueur qui ne subit pas ses dommages (Board Eraser)
    private final Set<Integer> damageToLpLinks = new HashSet<>();          // Damage Eater
    private final Set<Integer> swappedLinks = new HashSet<>();             // Mystical Refpanel
    private final Set<Integer> drawDiscards = new HashSet<>();             // n° de maillon dont les pioches sont défaussées (Muko)
    private final List<int[]> summonLocks = new ArrayList<>();          // {joueur, tour d'activation, tour visé (-1 = pas commencé)}
    private final int[] extraSummonPending = new int[2];               // Double Summon : n° du tour où une 2e Invocation reste
    private final int[] extraSummonGranted = new int[2];               // … et où elle a déjà été donnée (non cumulable)
    private final Map<String, Integer> normalSummonNames = new HashMap<>();  // « joueur:tour:nom » → Invocations Normales (Where Arf Thou?)
    private final int[] normalSummonCount = new int[2];                 // Invocations Normales depuis le début du duel (Narrow Pass)
    private final Map<Integer, int[]> tempRaces = new HashMap<>();       // uid → {incarnation, Type, ordre, dernier tour} (D. Tribe)
    private final List<Object[]> delayedDestroy = new ArrayList<>();    // {carte, incarnation, n° de tour} : End Phase
    /** Sacrifices et défausses du tour : {n° de tour, joueur, Type (ordinal, -1 = pas un monstre), 1 = sacrifice / 0 = défausse}. */
    private final List<int[]> turnTributesAndDiscards = new ArrayList<>();
    /** Compteur « remplace une destruction par effet » (Magic Reflector), visible sur la carte. */
    static final String DESTRUCTION_SHIELD = "shown_shield";
    /** Monstres passés par un calcul des dommages : uid → {incarnation, n° de tour} (After the Struggle). */
    private final Map<Integer, int[]> turnBattlers = new HashMap<>();
    /** Effets différés de ce tour : {n° de tour, "battle_end" | "end_phase", carte source, contrôleur, Resolution}. */
    private final List<Object[]> phaseHooks = new ArrayList<>();
    private final Map<Integer, int[]> positionLocks = new HashMap<>();  // uid → {incarnation, tour} : position figée ce tour
    private final Map<Integer, int[]> twiceShieldUsed = new HashMap<>();    // Shield Wing : {incarnation, tour, utilisations}
    private final Map<Integer, int[]> battleShieldUsed = new HashMap<>();   // Gyroid : uid → {incarnation, tour} du bouclier utilisé
    /** Dimension Wall : n° de l'attaque dont les dommages de combat de {@code reflectPlayer} sont renvoyés. */
    private int attackSerial, reflectAttack = -1, reflectPlayer = -1, answeredAttack = -1;
    private final Map<Integer, int[]> attackBans = new HashMap<>();     // uid → {incarnation, dernier tour sans attaque}
    private final Map<Integer, int[]> attackOnly = new HashMap<>();     // uid → {incarnation, tour, seule cible permise}

    public DuelEngine(CardRepository cards, CardScriptRegistry scripts, DuelConfig config, long seed) {
        this.cards = cards;
        this.scripts = scripts;
        this.config = config;
        this.state = new DuelState(config.startingLp());
        this.rng = new SplittableRandom(seed);
        for (int p = 0; p < 2; p++) { int me = p; state.player(p).setMonsterCap(() -> monsterCap(me)); state.player(p).setFieldCap(this::fieldCap); }
    }

    /**
     * Kaiser Colosseum : nombre maximal de monstres de {@code player} après en avoir placé un — celui des monstres de
     * l'adversaire qui contrôle la carte face recto (non annulée), s'il en a au moins 1.
     */
    /** Spatial Collapse : 5 cartes au plus par joueur sur le Terrain tant qu'une carte face recto (non annulée) porte la règle. */
    private int fieldCap() { return ruleActive(EffectParts.RestrictionKind.MAX_FIVE_CARDS_ON_FIELD) ? 5 : Integer.MAX_VALUE; }

    private int monsterCap(int player) {
        PlayerState opp = state.player(DuelState.opponentOf(player));
        for (CardInstance src : opp.spellTraps()) {
            if (!src.isFaceUp() || !hasOwnRule(src, EffectParts.RestrictionKind.LIMITS_OPPONENT_MONSTERS) || effectsNegated(src)) continue;
            int n = opp.monsters().size();
            if (n > 0) return n;
        }
        return Integer.MAX_VALUE;
    }

    public DuelState state() { return state; }

    // =====================================================================================
    // Démarrage
    // =====================================================================================

    /**
     * Duel en 2 contre 2 (Tag Duel, règle OCG : docs/TAG_DUEL.md). {@code team0} / {@code team1} = les Decks des deux
     * Duellistes de chaque camp, dans l'ordre de jeu (siège 0 joue le premier tour de son camp). Chacun pioche 5 cartes ;
     * l'équipe {@code firstPlayer} commence, puis A → C → B → D.
     */
    public List<DuelEvent> startTag(List<DuelDeck> team0, List<DuelDeck> team1, int firstPlayer) {
        if (team0.size() != 2 || team1.size() != 2) throw new IllegalArgumentException("2 Decks par équipe");
        events.clear();
        stepBreaks.clear();
        triggerScan = 0;
        tag = true;
        state.enableTagDuel();
        List<List<DuelDeck>> teams = List.of(team0, team1);
        for (int p = 0; p < 2; p++) {
            for (int seat = 0; seat < 2; seat++) {
                DuelDeck d = teams.get(p).get(seat);
                for (long id : d.main()) state.createCard(cards.get(id), p, seat, ZoneType.DECK);
                for (long id : d.extra()) state.createCard(cards.get(id), p, seat, ZoneType.EXTRA_DECK);
            }
            state.shuffleDeck(p, rng);
            for (int seat = 1; seat >= 0; seat--) {                        // chaque Duelliste pioche sa main de départ
                state.setActiveSeat(p, seat);
                for (int i = 0; i < config.startingHand(); i++) draw(p);
            }
        }
        startTurn(firstPlayer);
        checkStateBased();
        if (state.isOver()) events.add(new DuelEvent.DuelEnded(state.winner(), state.endReason()));
        return flush();
    }

    /** Duel en 2 contre 2 ({@link #startTag}). */
    public boolean isTagDuel() { return tag; }

    private boolean tag;
    private final int[] campTurns = new int[2];                       // tours déjà commencés par chaque camp

    private boolean keepDeckOrder;

    /** Duels guidés : les decks ne sont pas mélangés au départ (le premier id est le dessus du Deck). Avant {@link #start}. */
    public void keepDeckOrder() { keepDeckOrder = true; }

    public List<DuelEvent> start(DuelDeck deck0, DuelDeck deck1, int firstPlayer) {
        events.clear();
        stepBreaks.clear();
        triggerScan = 0;
        DuelDeck[] decks = {deck0, deck1};
        for (int p = 0; p < 2; p++) {
            for (long id : decks[p].main()) state.createCard(cards.get(id), p, ZoneType.DECK);
            for (long id : decks[p].extra()) state.createCard(cards.get(id), p, ZoneType.EXTRA_DECK);
            if (!keepDeckOrder) state.shuffleDeck(p, rng);
            for (int i = 0; i < config.startingHand(); i++) draw(p);
        }
        startTurn(firstPlayer);
        checkStateBased();                               // ex. Exodia dans la main de départ
        if (state.isOver()) events.add(new DuelEvent.DuelEnded(state.winner(), state.endReason()));
        return flush();
    }

    // =====================================================================================
    // Décision en attente
    // =====================================================================================

    public PendingDecision pendingDecision() {
        if (state.isOver()) return new PendingDecision.DuelOver(-1, state.winner(), state.endReason());
        if (pendingSelect != null) return pendingSelect;
        if (!pendingTriggers.isEmpty()) {
            PendingTrigger t = pendingTriggers.peek();
            CardInstance c = state.card(t.uid());
            EffectDefinition e = effect(c, t.key());
            return new PendingDecision.PlaceTrigger(t.player(), describe(c, e, t.player()), skippable(t, e));
        }
        if (discardNow()) {
            List<Integer> hand = state.player(discardPending).hand().stream().map(c -> c.uid).toList();
            return new PendingDecision.DiscardExcess(discardPending, hand.size() - handLimit(discardPending), hand);
        }
        if (responseWindow != null || !state.chain().isEmpty()) {
            int p = state.priorityPlayer();
            return new PendingDecision.RespondWindow(p, responseWindow, activatable(p));
        }
        return new PendingDecision.OpenGameState(state.turnPlayer(), activatable(state.turnPlayer()));
    }

    /** Effets que {@code player} peut activer MAINTENANT (sert aussi à la surbrillance UI). */
    public List<ActivatableEffect> activatable(int player) {
        List<ActivatableEffect> out = new ArrayList<>();
        for (CardInstance c : state.allCards()) {
            if (c.zone() != ZoneType.HAND && !c.zone().isOnField() && !graveSpellUsable(c) && !hasGraveEffect(c)) continue;
            for (EffectDefinition e : effectsOf(c)) {
                if (canActivate(player, c, e)) out.add(describe(c, e, player));
            }
        }
        return out;
    }

    /** La définition de cet effet (null si la carte ne l'a pas) : ses déclarations (destruction, soin…) guident les bots. */
    public EffectDefinition effect(int uid, String key) {
        CardInstance c = state.card(uid);
        return c == null ? null : effectsOf(c).stream().filter(e -> e.key().equals(key)).findFirst().orElse(null);
    }

    /** Ces cibles seraient-elles acceptées (règle d'ensemble comprise : Two-Pronged Attack) ? */
    public boolean targetsAccepted(int player, int uid, String key, List<Integer> targets) {
        CardInstance c = state.card(uid);
        EffectDefinition e = effect(uid, key);
        if (e == null || e.targeting().afterCost()) return true;
        return e.targeting().setAllowed(new Ctx(c, player, List.of()), targets.stream().map(state::card).toList());
    }

    /** Cible de l'attaque en cours (-1 : directe, ou aucune attaque) : elle est annoncée aux deux joueurs. */
    public int attackTarget() { return pendingAttack == null ? Action.DeclareAttack.DIRECT : pendingAttack[1]; }

    /** Peut payer le prix de la carte jouée depuis la main (Chain Energy) ? */
    public boolean canPayToPlay(int player, CardInstance c) { return canPayHandTax(player, c, false); }

    /** Cette attaque serait-elle acceptée maintenant (mêmes contrôles que la déclaration, sans rien changer) ? */
    public boolean canAttack(int player, int attackerUid, int targetUid) {
        if (player != state.turnPlayer() || state.phase() != Phase.BATTLE || state.battleStep() != BattleStep.BATTLE
                || !state.chain().isEmpty() || responseWindow != null || pendingAttack != null) return false;
        CardInstance atk = state.card(attackerUid);
        return atk != null && atk.zone() == ZoneType.MONSTER_ZONE && atk.controller() == player && inAttackingPosition(atk)
                && (atk.uid == replayAttacker || atk.attacksThisTurn() < attacksAllowed(atk))
                && attackError(player, atk, targetUid) == null;
    }

    /** Cette Invocation Normale (ou Pose) depuis la main serait-elle acceptée ? (hors contrôle de phase) */
    public boolean canNormalSummon(int player, CardInstance c, List<Integer> tributeUids, boolean set) {
        return normalSummonError(player, c, tributeUids, set, false) == null;
    }

    /** Changement de position manuel permis pour ce monstre (hors contrôle de phase). */
    public boolean canChangePosition(int player, CardInstance c) {
        return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == player && c.position().isFaceUp()
                && c.turnPlaced() != state.turnNumber() && !c.positionChangedThisTurn()
                && !c.data.monster().isLink()                                  // un monstre Lien est toujours en attaque
                && !restricted(c, EffectParts.RestrictionKind.FORCED_DEFENSE)  // ex. Dragon Capture Jar
                && !restricted(c, EffectParts.RestrictionKind.FORCED_ATTACK)   // ex. Final Attack Orders
                && !restricted(c, EffectParts.RestrictionKind.CANNOT_CHANGE_POSITION)   // ex. Spellbinding Circle
                && !positionLocked(c);                                         // ex. Curse of Fiend, Dark Zebra
    }

    // =====================================================================================
    // Soumission d'actions
    // =====================================================================================

    public SubmitResult submit(int player, Action action) {
        if (state.isOver()) return SubmitResult.rejected(E_DUEL_OVER, pendingDecision());
        // un choix de résolution est en attente : seuls ce choix (et l'abandon) sont possibles
        if (pendingSelect != null && !(action instanceof Action.Select) && !(action instanceof Action.Surrender))
            return SubmitResult.rejected(E_CHAIN_OPEN, pendingDecision());
        if (linkRun == null) {          // question tardive : les événements du maillon attendent sa fin (déclencheurs)
            events.clear();
            stepBreaks.clear();
            triggerScan = 0;
        }
        boolean inMain1 = state.phase() == Phase.MAIN1;
        boolean startOfMain1 = mainPhase1Untouched;
        String error = switch (action) {
            case Action.Surrender s -> { state.endDuel(DuelState.opponentOf(player), "surrender"); yield null; }
            case Action.Pass p -> pass(player);
            case Action.Activate a -> activate(player, a);
            case Action.NextPhase n -> nextPhase(player);
            case Action.NormalSummon s -> normalSummon(player, s.handUid(), s.tributeUids(), false, s.zone());
            case Action.SetMonster s -> normalSummon(player, s.handUid(), s.tributeUids(), true, s.zone());
            case Action.FlipSummon f -> flipSummon(player, f.uid());
            case Action.ChangePosition c -> changePosition(player, c.uid());
            case Action.SetSpellTrap s -> setSpellTrap(player, s.handUid(), s.zone());
            case Action.DeclareAttack d -> declareAttack(player, d.attackerUid(), d.targetUid());
            case Action.Discard d -> discard(player, d.handUids());
            case Action.Select s -> select(player, s.uids());
            case Action.ActivatePendulumScale p -> activatePendulumScale(player, p.handUid(), p.zone());
            case Action.ProcedureSummon p -> procedureSummon(player, p.extraUid(), p.materialUids(), p.zone());
            case Action.PendulumSummon p -> pendulumSummon(player, p.uids(), p.zones());
        };
        if (error != null) {
            if (linkRun == null) {
                events.clear();
                stepBreaks.clear();
                triggerScan = 0;
            }
            return SubmitResult.rejected(error, pendingDecision());
        }
        if (inMain1 && startOfMain1) mainPhase1Untouched = false;     // une action acceptée pendant la Main Phase 1
        if (linkRun != null && !state.isOver())             // au milieu d'une résolution : ni règles ni déclencheurs
            return new SubmitResult(true, null, List.of(), pendingDecision());
        checkStateBased();
        if (!state.isOver()) collectTriggers();             // effets « Quand… / Si… » déclenchés par ces événements
        if (runLaterEffects()) {                            // Layard the Liberator : ce qu'ils ont fait peut déclencher d'autres effets
            checkStateBased();
            if (!state.isOver()) collectTriggers();
        }
        if (endPhaseHeld && pendingSelect == null && !state.isOver()) {
            endPhaseHeld = false;
            openEndPhaseWindow();
        }
        if (!state.isOver()) holdOrReleaseTriggers();
        dropImpossibleTriggers();
        if (!state.isOver() && discardNow() && state.player(discardPending).hand().size() <= handLimit(discardPending)) {
            int done = discardPending;
            discardPending = -1;
            endTurnThenStart(DuelState.opponentOf(done));
            checkStateBased();                              // le tour suivant a ses propres déclencheurs
            if (!state.isOver()) collectTriggers();
            if (!state.isOver()) holdOrReleaseTriggers();
            dropImpossibleTriggers();
        }
        if (state.isOver()) events.add(new DuelEvent.DuelEnded(state.winner(), state.endReason()));
        if (mutedPlayer >= 0 && pendingDecision() instanceof PendingDecision.OpenGameState) mutedPlayer = -1;
        return new SubmitResult(true, null, flush(), pendingDecision());
    }

    // ---------------------------------------------------------------- invocations

    private String requireOpenMainPhase(int player) {
        if (player != state.turnPlayer()) return E_NOT_YOUR_TURN;
        if (!state.phase().isMain()) return E_WRONG_PHASE;
        if (!state.chain().isEmpty() || responseWindow != null || !pendingTriggers.isEmpty()) return E_CHAIN_OPEN;
        return null;
    }

    private String normalSummon(int player, int handUid, List<Integer> tributeUids, boolean set, int wantedZone) {
        String err = requireOpenMainPhase(player);
        if (err != null) return err;
        CardInstance c = state.card(handUid);
        if (c != null && c.zone() == ZoneType.MONSTER_ZONE && !set) {      // Gemini : 2e Invocation Normale sur le Terrain
            err = geminiSummonError(player, c, false);
            if (err != null || !tributeUids.isEmpty()) return err != null ? err : E_TRIBUTES;
            placeGeminiSummon(player, c, false);
            return null;
        }
        err = normalSummonError(player, c, tributeUids, set, false);
        return err != null ? err : placeNormalSummon(player, c, tributeUids, set, wantedZone, false);
    }

    /** Pourquoi ce Gemini face recto ne peut pas être Invoqué Normalement une 2e fois (null = possible). */
    private String geminiSummonError(int player, CardInstance c, boolean byEffect) {
        if (c == null || c.zone() != ZoneType.MONSTER_ZONE || c.controller() != player || !c.isFaceUp() || !dormant(c))
            return E_INVALID_CARD;
        if (prohibited(c)) return E_PROHIBITED;
        if (summonForbidden(false, player) || summonLocked(player) || levelLocked(c, player) || restricted(c, EffectParts.RestrictionKind.NO_NORMAL_SUMMON)
                || opponentForbids(player, EffectParts.RestrictionKind.OPPONENT_CANNOT_SUMMON_OR_SET_MONSTERS)
                || cannotNormalSummonOrSet(player)
                || opponentSourceRule(player, EffectParts.RestrictionKind.OPPONENT_CANNOT_NORMAL_SUMMON))
            return E_SUMMON_FORBIDDEN;
        return !byEffect && state.player(player).normalSummonUsed() ? E_ALREADY_SUMMONED : null;
    }

    private final java.util.Map<String, Integer> extraSummonTurns = new java.util.HashMap<>();   // « joueur:nom » → tour de l'Invocation en plus

    /**
     * Brain Research Lab : carte face recto qui permet à {@code c} une Invocation Normale en plus. Elle vaut aussi quand
     * l'Invocation Normale du tour a servi à un monstre concerné et que {@code c} ne l'est pas (l'ordre ne compte pas).
     */
    private CardInstance extraSummonSource(int player, CardInstance c) { return extraSummonSource(player, c, true); }

    /** {@code tribute} : l'Invocation demandée est face recto par Sacrifice (Jester). */
    private CardInstance extraSummonSource(int player, CardInstance c, boolean tribute) {
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || src.controller() != player || effectsNegated(src)) continue;
            if (tribute && hasOwnRule(src, EffectParts.RestrictionKind.EXTRA_TRIBUTE_SUMMON)
                    && !usedExtra(player, src) && ownRuleAllows(src, EffectParts.RestrictionKind.EXTRA_TRIBUTE_SUMMON, c)) return src;
            if (!hasOwnRule(src, EffectParts.RestrictionKind.EXTRA_NORMAL_SUMMON)) continue;
            Integer used = extraSummonTurns.get(player + ":" + src.data.name());
            if (used != null && used == state.turnNumber()) continue;
            CardInstance first = normalSlot[player] != null && (int) normalSlot[player][1] == state.turnNumber() ? (CardInstance) normalSlot[player][0] : null;
            if (ownRuleAllows(src, EffectParts.RestrictionKind.EXTRA_NORMAL_SUMMON, c)
                    || first != null && first != src && ownRuleAllows(src, EffectParts.RestrictionKind.EXTRA_NORMAL_SUMMON, first)) return src;
        }
        return null;
    }

    private boolean usedExtra(int player, CardInstance src) {
        Integer used = extraSummonTurns.get(player + ":" + src.data.name());
        return used != null && used == state.turnNumber();
    }

    private boolean extraTribute(int player, CardInstance c, List<Integer> tributeUids) {
        return extraTributeTurn[player] == state.turnNumber() && !tributeUids.isEmpty() && effectiveLevel(c) >= 7;
    }

    private final int[] spellTrapActivationTurn = new int[2];     // dernier tour où ce joueur a activé une carte Magie/Piège

    private final Object[][] normalSlot = new Object[2][];     // {monstre qui a pris l'Invocation Normale, tour}

    private void useNormalSummon(int player, CardInstance c, boolean set) {
        if (state.player(player).normalSummonUsed() && !set) {
            CardInstance lab = extraSummonSource(player, c);
            if (lab != null) {
                extraSummonTurns.put(player + ":" + lab.data.name(), state.turnNumber());
                Ctx ctx = new Ctx(lab, player, List.of());
                ctx.setCardCounter(lab, "shown_counter", ctx.cardCounter(lab, "shown_counter") + 1);
                return;
            }
        }
        if (!set) normalSlot[player] = new Object[]{c, state.turnNumber()};
        useNormalSummon(player);
    }

    @SuppressWarnings("unchecked")
    private boolean extraNamed(int player, CardInstance c) {
        return extraNamed[player] instanceof Object[] x && (int) x[0] == state.turnNumber() && ((java.util.function.Predicate<CardInstance>) x[1]).test(c);
    }

    /** Card Advance : une Invocation / Pose par Sacrifice en plus, ce tour. */
    private boolean extraTribute(int player) {
        return extraTributeGranted[player] == state.turnNumber() && extraTributeSpent[player] != state.turnNumber();
    }

    /** L'Invocation Normale est prise et rien d'autre qu'un Sacrifice (Card Advance) ne permet celle-ci. */
    private boolean onlyByExtraTribute(int player, CardInstance c, boolean set) {
        return state.player(player).normalSummonUsed() && (set || extraSummonSource(player, c) == null && !extraNamed(player, c));   // Sacrifice : vérifié avec la liste
    }

    private void useNormalSummon(int player) {
        if (extraNormalTurn[player] == state.turnNumber() && extraNormal[player] > 0) extraNormal[player]--;   // Chain Summoning
        else if (extraSummonPending[player] == state.turnNumber()) extraSummonPending[player] = 0;
        else state.player(player).setNormalSummonUsed(true);
    }

    /** Pour les bots : ce Gemini peut-il être Invoqué une 2e fois maintenant (Main Phase ouverte) ? */
    public boolean canGeminiSummon(int player, CardInstance c) {
        return requireOpenMainPhase(player) == null && geminiSummonError(player, c, false) == null;
    }

    private void placeGeminiSummon(int player, CardInstance c, boolean byEffect) {
        c.unlockGemini();
        c.markSummonedThisTurn();
        if (!byEffect) useNormalSummon(player);
        else if (state.chain().isEmpty()) summonedByEffect = c;
        events.add(new DuelEvent.Summoned(c.uid, player, SummonType.NORMAL));
        if (!byEffect) openResponseWindow("summon:" + c.uid);
    }

    /** Ce qui interdit d'Invoquer / Poser ce monstre de la main quels que soient les Sacrifices (null = rien). */
    private String normalSummonForbidden(int player, CardInstance c, boolean set, boolean byEffect) {
        if (prohibited(c)) return E_PROHIBITED;
        if (set && hasOwnRule(c, EffectParts.RestrictionKind.TRIBUTE_SUMMON_EITHER_SIDE)) return E_SUMMON_FORBIDDEN;
        if ((!set || faceDownForbidden()) && summonForbidden(false, player)) return E_SUMMON_FORBIDDEN;
        if (!set && levelLocked(c, player)) return E_SUMMON_FORBIDDEN;
        if (summonLocked(player) || opponentForbids(player, EffectParts.RestrictionKind.OPPONENT_CANNOT_SUMMON_OR_SET_MONSTERS))
            return E_SUMMON_FORBIDDEN;                                           // Non Aggression Area, Judgment of the Pharaoh (Pose comprise)
        if (set && (cannotSet(player) || monsterSetForbidden(player))) return E_SUMMON_FORBIDDEN;                 // Searchlightman
        if (!set && (restricted(c, EffectParts.RestrictionKind.NO_NORMAL_SUMMON)                           // Narrow Pass
                || hasOwnRule(c, EffectParts.RestrictionKind.NO_NORMAL_SUMMON))) return E_SUMMON_FORBIDDEN;   // « (but can be Normal Set) »
        if (!set && !summonConditionMet(c, player)) return E_SUMMON_FORBIDDEN;     // Guardians (la Pose reste permise)
        if (!set && (controllerRule(player, EffectParts.RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON)
                || opponentSourceRule(player, EffectParts.RestrictionKind.OPPONENT_CANNOT_NORMAL_SUMMON))) return E_SUMMON_FORBIDDEN;   // Rhongomyniad
        if (!set) for (EffectDefinition e : effectsOf(c))                         // Masked Chameleon
            if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.NORMAL_SUMMON_REQUIRES
                    && !e.restriction().affected().test(new Ctx(c, player, List.of()), c)) return E_SUMMON_FORBIDDEN;
        if (!byEffect && onlyByExtraTribute(player, c, set)
                && !(extraTribute(player) && SummonRules.tributesRequired(effectiveLevel(c)) > 0)
                && (set || extraTributeTurn[player] != state.turnNumber())) return E_ALREADY_SUMMONED;   // Hip Hippo, Card Advance
        if (cannotNormalSummonOrSet(player)) return E_SUMMON_FORBIDDEN;   // Boss Rush
        if (normalSummonBanned(player, set, false)) return E_SUMMON_FORBIDDEN;                                  // Spell Gear, Tour of Doom
        if (!set && summonBanned(c, player, EffectParts.RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_MATCHING)) return E_SUMMON_FORBIDDEN;
        if (summonBanned(c, player, EffectParts.RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_OR_SET_MATCHING)) return E_SUMMON_FORBIDDEN;
        return null;
    }

    /**
     * Pourquoi ce monstre de la main ne peut pas être Invoqué Normalement / Posé avec ces Sacrifices (null = possible).
     * {@code byEffect} : Invocation supplémentaire donnée par un effet (Ultimate Offering), hors de la limite d'une par tour.
     */
    private String normalSummonError(int player, CardInstance c, List<Integer> tributeUids, boolean set, boolean byEffect) {
        if (c == null || c.zone() != ZoneType.HAND || c.controller() != player || !SummonRules.canBeNormalSummoned(c.data)
                || cannotNormalSummon(c.data))
            return E_INVALID_CARD;
        String forbidden = normalSummonForbidden(player, c, set, byEffect);
        if (forbidden != null) return forbidden;
        // Hip Hippo : la 2e Invocation doit être une Invocation par Sacrifice d'un monstre de Niveau 7 ou plus
        if (!byEffect && !set && state.player(player).normalSummonUsed() && extraSummonSource(player, c, !tributeUids.isEmpty()) == null && !extraNamed(player, c)
                && !extraTribute(player, c, tributeUids)
                && !(extraTribute(player) && !tributeUids.isEmpty())) return E_ALREADY_SUMMONED;
        PlayerState ps = state.player(player);
        if (hasOwnRule(c, EffectParts.RestrictionKind.NORMAL_SUMMON_ONLY_WITHOUT_MONSTERS) && !ps.monsters().isEmpty())
            return E_INVALID_CARD;                                                   // Cave Dragon
        if (!tributeUids.isEmpty() && tributeSummonForbidden(c, player)) return E_SUMMON_FORBIDDEN;              // Arcana Force VI
        if (!set && uniqueCopyControlled(c, player)) return E_INVALID_CARD;       // Gravekeeper's Chief
        if (!set && warlordsForbid(c, player)) return E_SUMMON_FORBIDDEN;         // Rivalry of Warlords
        if (hasOwnRule(c, EffectParts.RestrictionKind.MUST_TRIBUTE_THREE)) {      // Ulevo, Meteo the Matchless
            if (set) return E_SUMMON_FORBIDDEN;
            // 2 monstres suffisent si l'un compte double (Génome) : la valeur totale (3) et le superflu sont vérifiés plus bas
            if (tributeUids.size() < 2 || !tributeUids.stream().allMatch(t -> state.card(t) != null && ownRuleAllows(c, EffectParts.RestrictionKind.MUST_TRIBUTE_THREE, state.card(t))))
                return E_TRIBUTES;
        }
        if (hasOwnRule(c, EffectParts.RestrictionKind.NEEDS_THREE_TRIBUTES) && tributeUids.size() != 3) return E_TRIBUTES;
        int side = tributeSide(c, tributeUids, player);          // Ra Sphere : le Terrain d'où viennent les 3 Sacrifices
        if (!byEffect && tributeUids.isEmpty() && onlyByExtraTribute(player, c, set)) return E_ALREADY_SUMMONED;   // Card Advance : par Sacrifice
        int required = tributesNeeded(c, tributeUids, set);
        boolean castle = !set && required > 0 && tributeUids.size() == 1 && tributedInstead(state.card(tributeUids.getFirst()), c, player);
        // Infernal Incinerator : 1 Sacrifice de 2000+ ATK et tout le reste de la main (au moins 1 carte) défaussé
        if (hasOwnRule(c, EffectParts.RestrictionKind.NORMAL_SUMMON_DISCARDS_HAND)) {
            required = 1;
            CardInstance t = tributeUids.size() == 1 ? state.card(tributeUids.getFirst()) : null;
            if (t == null || t.zone() != ZoneType.MONSTER_ZONE || effectiveAtk(t) < 2000 || ps.hand().size() < 2) return E_TRIBUTES;
        }
        CardInstance lent = borrowedTribute(player);                              // Soul Exchange : ce monstre adverse d'abord
        if (required > 0 && lent != null && !cannotBeTributed(lent, true) && !tributeUids.contains(lent.uid)) return E_TRIBUTES;
        if (required > 0 && c.data.monster().race() != MonsterRace.ZOMBIE && zombified()) return E_TRIBUTES;   // Zombie World
        if (required > 0 && ruleActive(EffectParts.RestrictionKind.NO_TRIBUTES)) return E_TRIBUTES;   // Mask of Restrict
        boolean oneMatching = hasOwnRule(c, EffectParts.RestrictionKind.ONLY_WITH_ONE_MATCHING_TRIBUTE);
        if (oneMatching && (tributeUids.size() != 1 || state.card(tributeUids.getFirst()) == null
                || !ownRuleAllows(c, EffectParts.RestrictionKind.ONLY_WITH_ONE_MATCHING_TRIBUTE, state.card(tributeUids.getFirst())))) return E_TRIBUTES;
        if (new HashSet<>(tributeUids).size() != tributeUids.size()) return E_TRIBUTES;
        int worth = castle ? required : 0;
        if (!castle) for (int t : tributeUids) {
            CardInstance tc = state.card(t);
            if (tc == null || tc.zone() != ZoneType.MONSTER_ZONE || tc.controller() != side && tc != lent && !stormTributable(player, tc) || cannotBeTributed(tc, true)) return E_TRIBUTES;
            if (tributeOnlyFor.containsKey(tc.uid) && !com.ygocraft.engine.effect.Filters.isArchetype(c, tributeOnlyFor.get(tc.uid))) return E_TRIBUTES;
            if (hasOwnRule(tc, EffectParts.RestrictionKind.TRIBUTABLE_ONLY_FOR) && !ownRuleAllows(tc, EffectParts.RestrictionKind.TRIBUTABLE_ONLY_FOR, c)) return E_TRIBUTES;
            if ((!set || hasOwnRule(c, EffectParts.RestrictionKind.NEEDS_THREE_TRIBUTES)) && hasOwnRule(c, EffectParts.RestrictionKind.TRIBUTES_MUST_MATCH) && !ownRuleAllows(c, EffectParts.RestrictionKind.TRIBUTES_MUST_MATCH, tc)) return E_TRIBUTES;
            worth += tributeWorth(tc, c);
        }
        if (tributeUids.stream().map(state::card).filter(t -> t != lent && t.controller() != side).count() > 1) return E_TRIBUTES;   // Stormforth : 1 seul
        if (worth < required) return E_TRIBUTES;
        if (!castle) for (int t : tributeUids) if (worth - tributeWorth(state.card(t), c) >= required && (required == 0
                || !ownRuleAllows(c, EffectParts.RestrictionKind.MAY_TRIBUTE_ANY_NUMBER_OF, state.card(t)))) return E_TRIBUTES;   // Sacrifice superflu
        PlayerState dest = state.player(side);
        if (required == 0 && dest.freeMonsterZone() < 0) return E_NO_ZONE;
        List<CardInstance> own = tributeUids.stream().map(state::card).filter(t -> t != lent && t.controller() == side && !castle).toList();   // seuls les monstres de ce Terrain libèrent ses zones
        if (!dest.roomForMonster(own.size())) return E_NO_ZONE;                          // Kaiser Colosseum, Sacrifices compris
        // tous les Sacrifices peuvent être dans des zones devenues inutilisables : il faut une zone après les Sacrifices
        if (dest.freeMonsterZone() < 0 && own.stream()
                .noneMatch(t -> t.sequence() < PlayerState.MONSTER_ZONES && !dest.monsterZoneBlocked(t.sequence()))) return E_NO_ZONE;
        return canPayHandTax(player, c, !set) ? null : E_HAND_TAX;               // Chain Energy
    }

    /** Terrain d'arrivée d'une Invocation Normale : le vôtre, sauf 3 Sacrifices adverses d'un Râ Mode Sphère. */
    private int tributeSide(CardInstance c, List<Integer> tributeUids, int player) {
        if (tributeUids.isEmpty() || !hasOwnRule(c, EffectParts.RestrictionKind.TRIBUTE_SUMMON_EITHER_SIDE)) return player;
        CardInstance t = state.card(tributeUids.getFirst());
        return t == null || t.controller() == player ? player : DuelState.opponentOf(player);
    }

    private CardInstance tributeFree;                         // Mausoleum of the Emperor : pendant l'Invocation par son effet
    private final int[] oneFewerTributeTurn = {-1, -1};       // Amarylease : prochaine Invocation Normale de ce tour

    /** Sacrifices que cette Invocation demande, avec ceux que le joueur propose (certains monstres en acceptent plus, moins ou aucun). */
    private int tributesNeeded(CardInstance c, List<Integer> tributeUids, boolean set) {
        if (c == tributeFree) return 0;
        int required = SummonRules.tributesRequired(effectiveLevel(c));
        if (hasOwnRule(c, EffectParts.RestrictionKind.MUST_TRIBUTE_THREE) || hasOwnRule(c, EffectParts.RestrictionKind.NEEDS_THREE_TRIBUTES)) return 3;
        if (required == 0) return 0;
        if (restricted(c, EffectParts.RestrictionKind.ONE_FEWER_TRIBUTE) && --required == 0) return 0;          // Simorgh, Bird of Ancestry
        if (!set && (required -= Math.min(required, restrictions(c, EffectParts.RestrictionKind.ONE_FEWER_TRIBUTE_SUMMON))) == 0) return 0;
        if (!set && oneFewerTributeTurn[c.controller()] == state.turnNumber() && tributeUids.size() < required && --required == 0) return 0;   // Amarylease
        if (!set && !ignoreGraveDiscount && required > 0 && tributeUids.size() < required && graveDiscount(c) != null && --required == 0) return 0;  // Constellar Sombre
        boolean notForSet = set && hasOwnRule(c, EffectParts.RestrictionKind.FEWER_TRIBUTES_NOT_FOR_SET);        // Majestic Mech
        // Moisture Creature : Invocation par Sacrifice possible avec 3 monstres au lieu de 2
        if (!set && required == 2 && tributeUids.size() == 3 && !notForSet && hasOwnRule(c, EffectParts.RestrictionKind.MAY_TRIBUTE_THREE)) required = 3;
        // Behemoth : Invocation / Pose avec 1 seul Sacrifice (qui ne vaut pas déjà 2) ; compteur TRIBUTES_KEY = 1
        if (required == 2 && tributeUids.size() == 1 && hasOwnRule(c, EffectParts.RestrictionKind.MAY_TRIBUTE_ONE) && !notForSet
                && state.card(tributeUids.getFirst()) != null && tributeWorth(state.card(tributeUids.getFirst()), c) < 2) required = 1;
        if ((!set || hasOwnRule(c, EffectParts.RestrictionKind.MAY_SET_WITH_ONE_TRIBUTE_TOO))
                && required == 2 && tributeUids.size() == 1 && state.card(tributeUids.getFirst()) != null                  // Gangi'el
                && ownRuleAllows(c, EffectParts.RestrictionKind.MAY_TRIBUTE_ONE_IF, state.card(tributeUids.getFirst()))) required = 1;
        // Fusilier Dragon : Invocation / Pose sans Sacrifice permise (le script lit le compteur NO_TRIBUTE_KEY)
        if (tributeUids.isEmpty() && !notForSet && hasOwnRule(c, EffectParts.RestrictionKind.MAY_SUMMON_WITHOUT_TRIBUTES)) required = 0;
        if (!set && restricted(c, EffectParts.RestrictionKind.NORMAL_SUMMONED_WITHOUT_TRIBUTES)) required = 0;   // Ancient Gear Factory
        if (!set && required > 0 && tributeUids.isEmpty() && restricted(c, EffectParts.RestrictionKind.ONE_SUMMON_WITHOUT_TRIBUTES)) required = 0;   // Vampire Sorcerer
        if (!set && tributeUids.isEmpty() && ownRuleAllows(c, EffectParts.RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, c)) required = 0;                     // Swift Gaia
        if (!set && tributeUids.isEmpty() && required > 0 && graveWaiver(c) != null) required = 0;                  // Necroshade
        if (tributeUids.isEmpty() && ownRuleAllows(c, EffectParts.RestrictionKind.MAY_SUMMON_OR_SET_WITHOUT_TRIBUTES_IF, c)) required = 0;  // Sirocco
        return required;
    }

    private void spendOneSummonWithoutTributes(CardInstance c) {
        for (var it = floatingRestrictions.iterator(); it.hasNext(); ) {
            Object[] f = it.next();
            if (f[1] == EffectParts.RestrictionKind.ONE_SUMMON_WITHOUT_TRIBUTES && (int) f[0] >= state.turnNumber()
                    && ((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], (int) f[4], List.of()), c)) { it.remove(); return; }
        }
    }

    private static final String WAIVER_USED = "~waiver_used";
    private final Map<String, Integer> graveDiscountTurns = new HashMap<>();   // « joueur:nom » → tour où la réduction a servi
    private boolean ignoreGraveDiscount;

    /** Carte envoyée ce tour au Cimetière qui ôte 1 Sacrifice à l'Invocation Normale de {@code c} (une fois par tour et par nom). */
    private CardInstance graveDiscount(CardInstance c) {
        if (!anyDeclares(EffectParts.RestrictionKind.GRAVEYARD_ONE_FEWER_TRIBUTE_THE_TURN_SENT)) return null;
        for (CardInstance g : state.player(c.controller()).graveyard()) {
            Integer used = graveDiscountTurns.get(c.controller() + ":" + g.data.id());
            if (used != null && used == state.turnNumber()) continue;
            if (new Ctx(g, c.controller(), List.of()).sentToGraveyardThisTurn(g)
                    && ownRuleAllows(g, EffectParts.RestrictionKind.GRAVEYARD_ONE_FEWER_TRIBUTE_THE_TURN_SENT, c) && !effectsNegated(g)) return g;
        }
        return null;
    }

    /** Carte du Cimetière (pas encore utilisée depuis qu'elle y est) qui dispense {@code c} de Sacrifices. */
    private CardInstance graveWaiver(CardInstance c) {
        for (CardInstance s : state.player(c.controller()).spellTraps()) {          // Sinister Yorishiro : une fois par tour
            int[] used = cardCounters.get(s.uid + ":" + WAIVER_USED);
            if (used != null && used[0] == s.incarnation() && used[1] == state.turnNumber()) continue;
            if (s.isFaceUp() && ownRuleAllows(s, EffectParts.RestrictionKind.WAIVES_ONE_TRIBUTE_SUMMON_EACH_TURN, c) && !effectsNegated(s)) return s;
        }
        for (CardInstance g : state.player(c.controller()).graveyard()) {
            int[] used = cardCounters.get(g.uid + ":" + WAIVER_USED);
            if (used != null && used[0] == g.incarnation()) continue;
            if (ownRuleAllows(g, EffectParts.RestrictionKind.GRAVEYARD_WAIVES_TRIBUTES, c) && !effectsNegated(g)) return g;
        }
        return null;
    }

    /** Hero Ring : {@code target} est équipé d'une carte qui interdit à {@code atk} de l'attaquer. */
    private boolean guardedAgainst(int targetUid, CardInstance atk) {
        for (CardInstance src : state.allCards())
            if (src.zone().isOnField() && src.isFaceUp() && Integer.valueOf(targetUid).equals(src.equippedToUid()) && !effectsNegated(src)
                    && ownRuleAllows(src, EffectParts.RestrictionKind.EQUIPPED_CANNOT_BE_ATTACKED_BY, atk)) return true;
        CardInstance target = state.card(targetUid);                    // Geomancer of the Ice Barrier
        return target != null && target.isFaceUp() && !effectsNegated(target)
                && ownRuleAllows(target, EffectParts.RestrictionKind.CANNOT_BE_ATTACKED_BY, atk);
    }

    /** Règle propre {@code kind} de {@code c} dont le filtre accepte {@code tested}. */
    private boolean ownRuleAllows(CardInstance c, EffectParts.RestrictionKind kind, CardInstance tested) {
        for (EffectDefinition e : effectsOf(c))
            if (e.restriction() != null && e.restriction().kind() == kind
                    && e.restriction().affected().test(new Ctx(c, c.controller(), List.of()), tested)) return true;
        return false;
    }

    /** CANNOT_BE_SPECIAL_SUMMONED posé « ce tour » : la règle propre à une carte (Esprit…) se lit sur elle, celle-ci non. */
    private boolean bannedThisTurn(CardInstance c) {
        for (Object[] f : floatingRestrictions)
            if (f[1] == EffectParts.RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED && (int) f[0] >= state.turnNumber()
                    && ((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], (int) f[4], List.of()), c)) return true;
        return false;
    }

    /** Invocation Normale / Pose déjà vérifiée par {@link #normalSummonError}. */
    private String placeNormalSummon(int player, CardInstance c, List<Integer> tributeUids, boolean set, int wantedZone, boolean byEffect) {
        if (!set && tributeUids.size() < SummonRules.tributesRequired(effectiveLevel(c))) oneFewerTributeTurn[player] = -1;   // Amarylease : consommé
        PlayerState ps = state.player(player);
        int required = tributesNeeded(c, tributeUids, set);
        if (!set && c != tributeFree) {          // la réduction du Cimetière n'est consommée que si elle a servi
            ignoreGraveDiscount = true;
            boolean needed = tributeUids.size() < tributesNeeded(c, tributeUids, false);
            ignoreGraveDiscount = false;
            CardInstance discount = needed ? graveDiscount(c) : null;
            if (discount != null) graveDiscountTurns.put(player + ":" + discount.data.id(), state.turnNumber());
        }
        CardInstance lentNow = borrowedTribute(player);
        int side = tributeSide(c, tributeUids, player);
        if (side == player && tributeUids.stream().map(state::card).anyMatch(t -> t != lentNow && t.controller() != player)) stormUsed[player] = state.turnNumber();
        boolean discardsHand = hasOwnRule(c, EffectParts.RestrictionKind.NORMAL_SUMMON_DISCARDS_HAND);
        boolean noTribute = !discardsHand && required == 0 && SummonRules.tributesRequired(effectiveLevel(c)) > 0
                && (hasOwnRule(c, EffectParts.RestrictionKind.MAY_SUMMON_WITHOUT_TRIBUTES) || !set && tributeUids.isEmpty()
                && !restricted(c, EffectParts.RestrictionKind.NORMAL_SUMMONED_WITHOUT_TRIBUTES)
                && ownRuleAllows(c, EffectParts.RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, c));
        // Necroshade : sa dispense n'est consommée que si aucune autre règle ne permettait déjà l'Invocation sans Sacrifice
        CardInstance waiver = !set && tributeUids.isEmpty() && !noTribute && SummonRules.tributesRequired(effectiveLevel(c)) > 0
                && !restricted(c, EffectParts.RestrictionKind.NORMAL_SUMMONED_WITHOUT_TRIBUTES)
                && !ownRuleAllows(c, EffectParts.RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, c) ? graveWaiver(c) : null;
        if (waiver != null) cardCounters.put(waiver.uid + ":" + WAIVER_USED, new int[]{waiver.incarnation(), state.turnNumber()});
        if (!set && tributeUids.isEmpty() && c != tributeFree && !noTribute && waiver == null && SummonRules.tributesRequired(effectiveLevel(c)) > 0
                && !restricted(c, EffectParts.RestrictionKind.NORMAL_SUMMONED_WITHOUT_TRIBUTES))
            spendOneSummonWithoutTributes(c);
        payHandTax(player, c, !set);

        // Legion the Fiend Jester : lu avant les Sacrifices (il peut être sacrifié pour sa propre Invocation en plus)
        CardInstance extraSource = !set && !byEffect && ps.normalSummonUsed() ? extraSummonSource(player, c, !tributeUids.isEmpty()) : null;
        if (discardsHand) for (CardInstance h : List.copyOf(ps.hand())) if (h != c) new Ctx(c, player, List.of()).paying().discard(h);
        for (int t : tributeUids) {
            CardInstance tc = state.card(t);                    // retourné au Deck (Kristya) : uid changé
            recordTribute(tc, player);
            boolean theirs = tc.controller() != player;
            var attr = tc.data.isMonster() ? attributeOf(tc) : null;      // lu sur le Terrain (Granmarg)
            int level = tc.data.isMonster() ? effectiveLevel(tc) : 0;       // idem (Gravekeeper's Oracle)
            moveCard(tc, ZoneType.GRAVEYARD, -1);
            if (theirs) removedBy.put(t, new int[]{tc.incarnation(), player});       // Coppelia : Sacrifié par l'adversaire (Soul Exchange)
            tributedFor.put(t, new int[]{tc.incarnation(), c.uid, attr == null ? -1 : attr.ordinal(), level, state.turnNumber()});      // Skull Knight #2
            if (tc.data.isMonster()) { tributeSummonMaterials[player]++; tributedForSummon.get(player).add(tc.data); }
        }
        // zone choisie par le joueur (glisser-déposer) si elle est libre après les sacrifices, sinon la première libre
        // sans la limite de Kaiser Colosseum : vérifiée avant les Sacrifices, elle peut revenir avec eux (Spell Canceller sacrifié)
        PlayerState dest = state.player(side);
        int zone = wantedZone >= 0 && wantedZone < PlayerState.MONSTER_ZONES && side == player && dest.monsterZoneUsable(wantedZone) ? wantedZone : dest.freeMonsterZoneUncapped();
        moveCard(c, ZoneType.MONSTER_ZONE, zone, side);
        cardCounters.put(c.uid + ":" + EffectContext.NORMAL_SUMMONED_COUNTER, new int[]{c.incarnation(), 1});
        // Light of Intervention : au lieu d'être Posé, le monstre est Invoqué Normalement en Défense face recto
        boolean faceUpDefense = set && faceDownForbidden();
        if (faceUpDefense) set = false;
        c.setPosition(faceUpDefense ? BattlePosition.FACE_UP_DEFENSE : set ? BattlePosition.FACE_DOWN_DEFENSE : BattlePosition.FACE_UP_ATTACK);
        c.setTurnPlaced(state.turnNumber());
        c.markSummonedThisTurn();
        // Obelisk : ni fenêtre de réponse, ni déclencheur sur cette Invocation
        boolean silent = !set && hasOwnRule(c, EffectParts.RestrictionKind.NO_ACTIVATION_ON_NORMAL_SUMMON);
        if (silent) silencedSummons.add(c.uid);
        if (!byEffect && !tributeUids.isEmpty() && extraTribute(player)) extraTributeSpent[player] = state.turnNumber();   // Card Advance d'abord
        else if (!byEffect && !set && extraNamed(player, c)) extraNamed[player] = null;         // Swap Frog : l'Invocation en plus d'abord
        else if (!byEffect && !set && state.player(player).normalSummonUsed() && extraSummonSource(player, c) == null
                && extraTribute(player, c, tributeUids)) extraTributeTurn[player] = -1;    // Hip Hippo : consommée
        else if (extraSource != null && !extraSource.zone().isOnField() && hasOwnRule(extraSource, EffectParts.RestrictionKind.EXTRA_TRIBUTE_SUMMON))
            extraSummonTurns.put(player + ":" + extraSource.data.name(), state.turnNumber());
        else if (!byEffect) useNormalSummon(player, c, set || faceUpDefense);
        else if (state.chain().isEmpty() && !silent) summonedByEffect = c;     // maillon 1 : l'adversaire pourra répondre à l'Invocation
        if (required > 0) cardCounters.put(c.uid + ":" + TRIBUTES_KEY, new int[]{c.incarnation(), required});   // Moisture Creature
        if (noTribute) cardCounters.put(c.uid + ":" + NO_TRIBUTE_KEY, new int[]{c.incarnation(), 1});
        if (set) {
            events.add(new DuelEvent.MonsterSet(c.uid, player));
            if (byEffect) return null;
            // l'adversaire peut répondre à la Pose (ex. Shadow of Eyes) : fenêtre ouverte seulement s'il a de quoi répondre
            openResponseWindow("set:" + c.uid);
            if (activatable(DuelState.opponentOf(player)).isEmpty()) {
                responseWindow = null;
                windowPassesNeeded = 1;
                state.setPriority(state.turnPlayer());
            }
        } else {
            SummonType type = required > 0 ? SummonType.TRIBUTE : SummonType.NORMAL;
            if (required > 0) cardCounters.put(c.uid + ":" + TRIBUTE_SUMMONED_KEY, new int[]{c.incarnation(), 1});   // Blast Held by a Tribute
            events.add(new DuelEvent.Summoned(c.uid, player, type));
            if (!byEffect && !silent) openResponseWindow("summon:" + c.uid);
        }
        return null;
    }

    private final Set<Integer> silencedSummons = new HashSet<>();
    private CardInstance summonedByEffect;                 // Ultimate Offering : fenêtre de réponse à ouvrir après la chaîne
    private Object[] lentMonster;                             // Soul Exchange : {monstre, incarnation, joueur, tour}
    private final int[] stormTurn = {-1, -1}, stormUsed = {-1, -1};   // The Monarchs Stormforth : tour d'activation / d'usage
    private final int[] extraTributeTurn = {-1, -1};                  // Performapal Hip Hippo : Invocation par Sacrifice en plus

    /** The Monarchs Stormforth : {@code player} peut encore Sacrifier ce tour ce monstre adverse pour une Invocation par Sacrifice. */
    public boolean stormTributable(int player, CardInstance c) {
        return stormTurn[player] == state.turnNumber() && stormUsed[player] != state.turnNumber() && c != null
                && c.zone() == ZoneType.MONSTER_ZONE && c.controller() != player;
    }

    /** Monstre adverse que {@code player} doit Sacrifier ce tour comme s'il le contrôlait (Soul Exchange), sinon null. */
    // shortcut: un seul monstre à la fois (le dernier ciblé), faire une liste si deux Soul Exchange le même tour doivent compter
    public CardInstance borrowedTribute(int player) {
        if (lentMonster == null || (int) lentMonster[2] != player || (int) lentMonster[3] != state.turnNumber()) return null;
        CardInstance c = (CardInstance) lentMonster[0];
        return c.incarnation() == (int) lentMonster[1] && c.zone() == ZoneType.MONSTER_ZONE && c.controller() != player ? c : null;
    }

    /** Ensembles de Sacrifices permis (vide = aucun possible ; une liste vide dedans = sans Sacrifice) pour cette Invocation par un effet. */
    private List<List<Integer>> legalTributes(int player, CardInstance c, boolean set) {
        List<Integer> pool = new ArrayList<>(state.player(player).monsters().stream().map(m -> m.uid).toList());
        if (borrowedTribute(player) != null) pool.add(borrowedTribute(player).uid);
        for (CardInstance m : state.player(DuelState.opponentOf(player)).monsters())
            if (stormTributable(player, m) && m != borrowedTribute(player)) pool.add(m.uid);
        if (!set) state.player(player).spellTraps().stream().filter(t -> tributedInstead(t, c, player)).forEach(t -> pool.add(t.uid));   // Ancient Gear Castle
        int max = Math.min(3, c.data.isMonster() && SummonRules.tributesRequired(effectiveLevel(c)) == 0 ? 0 : pool.size());
        List<List<Integer>> legal = new ArrayList<>();
        for (int mask = 0; mask < 1 << pool.size(); mask++) {
            if (Integer.bitCount(mask) > max) continue;
            List<Integer> uids = new ArrayList<>();
            for (int i = 0; i < pool.size(); i++) if ((mask >> i & 1) == 1) uids.add(pool.get(i));
            if (normalSummonError(player, c, uids, set, true) == null) legal.add(uids);
        }
        return legal;
    }

    /** Ancient Gear Castle : cette Magie face recto peut être sacrifiée à la place des Sacrifices requis pour {@code summoned}. */
    private boolean tributedInstead(CardInstance t, CardInstance summoned, int player) {
        if (t == null || t.zone() != ZoneType.SPELL_TRAP_ZONE || t.controller() != player || !t.isFaceUp() || effectsNegated(t)) return false;
        for (EffectDefinition e : effectsOf(t))
            if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.TRIBUTED_INSTEAD
                    && e.restriction().affected().test(new Ctx(t, player, List.of()), summoned)) return true;
        return false;
    }

    /** Nombre de Sacrifices que ce monstre vaut pour l'Invocation par Sacrifice de {@code summoned} (2 pour Double Coston). */
    private int tributeWorth(CardInstance tribute, CardInstance summoned) {
        if (summoned.data.isMonster() && effectiveLevel(summoned) >= 7                       // Advance Force
                && state.allCards().stream().anyMatch(src -> src.zone().isOnField() && src.isFaceUp() && src.controller() == summoned.controller()
                && !effectsNegated(src) && ownRuleAllows(src, EffectParts.RestrictionKind.DOUBLE_TRIBUTE_FOR_HIGH, tribute))) return 2;
        for (CardInstance eq : state.allCards())                                            // Saqlifice
            if (eq.zone() == ZoneType.SPELL_TRAP_ZONE && eq.isFaceUp() && Integer.valueOf(tribute.uid).equals(eq.equippedToUid())
                    && !effectsNegated(eq) && ownRuleAllows(eq, EffectParts.RestrictionKind.EQUIP_DOUBLE_TRIBUTE, summoned)) return 2;
        if (!tribute.isFaceUp() || effectsNegated(tribute)) return 1;
        for (EffectDefinition e : effectsOf(tribute))
            if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.DOUBLE_TRIBUTE
                    && e.restriction().affected().test(new Ctx(tribute, tribute.controller(), List.of()), summoned)) return 2;
        return 1;
    }

    /** Cette Invocation Flip serait-elle acceptée ? (hors contrôle de phase) */
    public boolean canFlipSummon(int player, CardInstance c) { return flipSummonError(player, c) == null; }

    private String flipSummonError(int player, CardInstance c) {
        if (normalSummonBanned(player, false, true)) return E_SUMMON_FORBIDDEN;                                // Tour of Doom
        if (c == null || c.zone() != ZoneType.MONSTER_ZONE || c.controller() != player
                || c.position() != BattlePosition.FACE_DOWN_DEFENSE
                || c.turnPlaced() == state.turnNumber() || c.positionChangedThisTurn())
            return E_INVALID_CARD;
        if (summonForbidden(false, player) || restricted(c, EffectParts.RestrictionKind.NO_FLIP_SUMMON)) return E_SUMMON_FORBIDDEN;
        if (!summonConditionMet(c, player)) return E_SUMMON_FORBIDDEN;           // Guardians
        if (uniqueCopyControlled(c, player)) return E_INVALID_CARD;               // Gravekeeper's Chief
        if (warlordsForbid(c, player)) return E_SUMMON_FORBIDDEN;                 // Rivalry of Warlords
        if (restricted(c, EffectParts.RestrictionKind.CANNOT_CHANGE_POSITION)) return E_INVALID_CARD;   // Gravity Axe - Grarl
        return null;
    }

    private String flipSummon(int player, int uid) {
        String err = requireOpenMainPhase(player);
        if (err != null) return err;
        CardInstance c = state.card(uid);
        String error = flipSummonError(player, c);
        if (error != null) return error;
        c.setPosition(BattlePosition.FACE_UP_ATTACK);
        c.markPositionChanged();
        events.add(new DuelEvent.PositionChanged(uid, BattlePosition.FACE_UP_ATTACK, BattlePosition.FACE_DOWN_DEFENSE));
        events.add(new DuelEvent.Summoned(uid, player, SummonType.FLIP));
        if (!destroyOnFlipSummon(c)) queueFlipTriggers(c);
        for (PendingTrigger t : pendingTriggers) summonTriggers.put(t, uid);
        boolean flipPending = !pendingTriggers.isEmpty();
        openResponseWindow("summon:" + uid);
        if (flipPending && !summonNegatorAvailable()) responseWindow = null;
        return null;
    }

    private final Set<Integer> silencedFlipSummons = new HashSet<>();

    /** Goblin Fan : détruit le monstre qui vient d'être Invoqué par Flip ; ses effets ne s'activent pas à ce moment. */
    private boolean destroyOnFlipSummon(CardInstance monster) {
        for (CardInstance src : List.copyOf(state.allCards())) {
            if (!src.zone().isOnField() || !src.isFaceUp() || effectsNegated(src)) continue;
            Ctx ctx = new Ctx(src, src.controller(), List.of());
            if (effectsOf(src).stream().anyMatch(e -> e.restriction() != null
                    && e.restriction().kind() == EffectParts.RestrictionKind.DESTROYED_WHEN_FLIP_SUMMONED
                    && e.restriction().affected().test(ctx, monster))) {
                silencedFlipSummons.add(monster.uid);
                ctx.destroy(monster);
                return true;
            }
        }
        return false;
    }

    private String changePosition(int player, int uid) {
        String err = requireOpenMainPhase(player);
        if (err != null) return err;
        CardInstance c = state.card(uid);
        if (!canChangePosition(player, c)) return E_INVALID_CARD;
        BattlePosition np = c.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
        BattlePosition old = c.position();
        c.setPosition(np);
        c.markPositionChanged();
        events.add(new DuelEvent.PositionChanged(uid, np, old));
        // l'adversaire peut répondre au changement de position (Tragedy) : fenêtre ouverte seulement s'il a de quoi répondre
        openResponseWindow("position:" + uid);
        if (activatable(DuelState.opponentOf(player)).isEmpty()) {
            responseWindow = null;
            windowPassesNeeded = 1;
            state.setPriority(state.turnPlayer());
        }
        return null;
    }

    private String setSpellTrap(int player, int handUid, int wantedZone) {
        String err = requireOpenMainPhase(player);
        if (err != null) return err;
        CardInstance c = state.card(handUid);
        if (c == null || c.zone() != ZoneType.HAND || c.controller() != player
                || c.data.isMonster() && !hasOwnRule(c, EffectParts.RestrictionKind.MAY_BE_SET_AS_SPELL)) return E_INVALID_CARD;
        if (prohibited(c)) return E_PROHIBITED;
        if (hasOwnRule(c, EffectParts.RestrictionKind.PLACED_ONLY_BY_EFFECT)) return E_INVALID_CARD;
        PlayerState ps = state.player(player);
        if (!(c.data.isSpell() && c.data.spellType() == SpellType.FIELD) && ps.freeSpellTrapZone() < 0) return E_NO_ZONE;
        if (spellTrapsLocked() || cannotSetSpellTraps(player)) return E_SPELL_TRAPS_LOCKED;   // Cold Wave, Searchlightman
        if (!payHandTax(player, c, false)) return E_HAND_TAX;                // Chain Energy
        Object[] lent = borrowedEntry(c);                                    // Graverobber
        if (c.data.isSpell() && c.data.spellType() == SpellType.FIELD) {
            if (ps.fieldZone() != null) moveCard(ps.fieldZone(), ZoneType.GRAVEYARD, -1);
            moveCard(c, ZoneType.FIELD_ZONE, 0, player);
        } else {
            int zone = wantedZone >= 0 && wantedZone < PlayerState.SPELL_TRAP_ZONES && ps.spellTrapZoneUsable(wantedZone)
                    ? wantedZone : ps.freeSpellTrapZone();
            if (zone < 0) return E_NO_ZONE;
            moveCard(c, ZoneType.SPELL_TRAP_ZONE, zone, player);
        }
        c.setFaceUp(false);
        c.setTurnPlaced(state.turnNumber());
        events.add(new DuelEvent.SpellTrapSet(c.uid, player));
        if (lent != null) lent[1] = c.incarnation();         // Posée : toujours prêtée, pas encore utilisée (EDOPro)
        return null;
    }

    private final List<Object[]> borrowed = new ArrayList<>();             // {carte, incarnation, dommages} (Graverobber)
    private final Map<Integer, Integer> linkDamage = new HashMap<>();      // maillon → dommages après sa résolution

    /** La carte prêtée est activée (depuis la main ou Posée) : renvoie les dommages que son utilisateur subira (0 = carte normale). */
    private int takeBorrowed(CardInstance c) {
        Object[] b = borrowedEntry(c);
        if (b == null) return 0;
        borrowed.remove(b);
        return (int) b[2];
    }

    private Object[] borrowedEntry(CardInstance c) {
        for (Object[] b : borrowed) if (b[0] == c && (int) b[1] == c.incarnation()) return b;
        return null;
    }

    private void borrowDamage(CardInstance c, int player, int amount) {
        if (amount <= 0) return;
        events.add(new DuelEvent.EffectDamage(player, amount, c.uid));
        changeLp(player, -amount);
    }

    /**
     * Invocation Synchro / Xyz / Lien (mécanique déduite du cadre). Matériels : monstres face recto contrôlés, distincts,
     * conformes à {@link com.ygocraft.engine.summon.MaterialRules}. Synchro et Lien : matériels au Cimetière ;
     * Xyz : ils deviennent des unités de matériel. Zone : Master Rule 5 en comptant les zones libérées par les matériels.
     */
    /**
     * Ce que l'écran doit faire pour la procédure d'Invocation de cette carte (il ne le devine plus d'après le texte) :
     * le bouton existe si le marqueur existe, et les monstres à désigner dépendent de sa valeur.
     */
    private void procedureMarker(List<DuelView.Marker> out, CardInstance c, int player) {
        EffectParts.SummonProcedure proc = summonProcedureOf(c.data);
        if (proc == null || proc.materials() == null || hasOwnRule(c, EffectParts.RestrictionKind.PROCEDURE_ONLY_FROM_DECK)) return;
        int pick = proc.banishCount() > 0 || proc.materials() instanceof EffectParts.NoMaterials          // le moteur demande, ou rien
                || hasOwnRule(c, EffectParts.RestrictionKind.PROCEDURE_ALSO_FROM_DECK)
                || !(proc.materials() instanceof EffectParts.OwnFieldOrTribute)
                && proc.materials().test(new Ctx(c, player, List.of()), List.of()) ? DuelView.Marker.PICK_NOTHING
                : proc.materials() instanceof EffectParts.OwnFieldOrTribute own && own.own().test(new Ctx(c, player, List.of()))
                ? DuelView.Marker.PICK_THEIRS_OR_NONE
                : proc.toOpponentField() ? DuelView.Marker.PICK_THEIRS
                : hasOwnRule(c, EffectParts.RestrictionKind.PROCEDURE_REMOVES_2_A_COUNTERS)
                || hasOwnRule(c, EffectParts.RestrictionKind.PROCEDURE_REMOVES_4_ICE_COUNTERS)
                || hasOwnRule(c, EffectParts.RestrictionKind.PROCEDURE_TRIBUTES_EITHER_FIELD) ? DuelView.Marker.PICK_BOTH
                : DuelView.Marker.PICK_OWN;
        out.add(new DuelView.Marker(c.uid, DuelView.Marker.PROCEDURE, pick));
        // grisé : procédure impossible, ou 4 Compteurs Glace absents (Snowdust Dragon)
        Ctx ice = new Ctx(c, player, List.of());
        if (hasOwnRule(c, EffectParts.RestrictionKind.PROCEDURE_REMOVES_4_ICE_COUNTERS)
                && state.allCards().stream().filter(x -> x.zone().isOnField()).mapToInt(x -> ice.cardCounter(x, EffectContext.ICE_COUNTER)).sum() < 4
                || procedureImpossible(c, player, proc))
            out.add(new DuelView.Marker(c.uid, DuelView.Marker.PROCEDURE_BLOCKED, 0));
    }

    /** Ce que {@link #handProcedure} refuserait quels que soient les matériels : l'écran ne doit alors rien proposer. */
    private boolean procedureImpossible(CardInstance m, int player, EffectParts.SummonProcedure proc) {
        if (proc.materials() instanceof EffectParts.OwnFieldOrTribute) {
            Ctx own = new Ctx(m, player, List.of());
            if (prohibited(m) || summonBlocked(m, player) || summonForbidden(true, player) || !summonConditionMet(m, player)) return true;
            if (proc.materials().test(own, List.of()) && !uniqueCopyControlled(m, player) && !warlordsForbid(m, player)
                    && state.player(player).freeMonsterZone() >= 0) return false;
            int them = DuelState.opponentOf(player);
            return ruleActive(EffectParts.RestrictionKind.NO_TRIBUTES) || warlordsForbid(m, them)
                    || state.player(them).monsters().stream().noneMatch(x -> !uniqueCopyControlled(m, them, x));
        }
        if (hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_ALSO_FROM_DECK)) return false;   // paire demandée par le moteur
        int side = proc.toOpponentField() ? DuelState.opponentOf(player) : player;
        if (prohibited(m) || summonBlocked(m, player) || summonForbidden(true, player) || !summonConditionMet(m, player)
                || uniqueCopyControlled(m, player) || warlordsForbid(m, side)) return true;
        if (proc.banishCount() > 0) return banishingProcedure(player, m, proc, true) != null;
        // « sans matériel » : la condition EST la procédure
        if (proc.materials() instanceof EffectParts.NoMaterials)
            return !proc.materials().test(new Ctx(m, player, List.of()), List.of()) || !procedureZone(side, 0);
        if (hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_ONLY_FROM_DECK)) return false;
        if (proc.selectsMaterials() && state.player(player).freeMonsterZone() < 0) return true;   // rien ne quitte le Terrain
        // avec matériels : aucun choix de monstres ne convient (Galaxy-Eyes sans 2 Sacrifices à 2000 ATK)
        boolean anySide = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_REMOVES_2_A_COUNTERS)
                || hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_REMOVES_4_ICE_COUNTERS)
                || hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_TRIBUTES_EITHER_FIELD);
        List<CardInstance> pool = state.allCards().stream()
                .filter(c -> c.zone() == ZoneType.MONSTER_ZONE && (anySide || c.controller() == side)).toList();
        Ctx ctx = new Ctx(m, player, List.of());
        for (int mask = 0; mask < 1 << pool.size(); mask++) {
            List<CardInstance> mats = new ArrayList<>();
            for (int i = 0; i < pool.size(); i++) if ((mask >> i & 1) != 0) mats.add(pool.get(i));
            if (proc.materials().test(ctx, mats)) return false;
        }
        return true;
    }

    private String procedureSummon(int player, int extraUid, List<Integer> materialUids, int wantedZone) {
        String err = requireOpenMainPhase(player);
        if (err != null) return err;
        if (extraUid == Action.ProcedureSummon.FROM_DECK) return deckProcedure(player);
        CardInstance m = state.card(extraUid);
        if (m != null && m.zone() == ZoneType.HAND) return handProcedure(player, m, materialUids);
        if (m != null && m.zone() == ZoneType.GRAVEYARD && m.owner == player
                && hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_ALSO_FROM_GRAVEYARD)) return handProcedure(player, m, materialUids);
        if (m == null || m.zone() != ZoneType.EXTRA_DECK || m.owner != player || !m.data.isMonster()) return E_INVALID_CARD;
        if (prohibited(m)) return E_PROHIBITED;
        if (summonBlocked(m, player)) return E_SUMMON_FORBIDDEN;
        if (summonForbidden(true, player) || warlordsForbid(m, player)) return E_SUMMON_FORBIDDEN;
        if (uniqueCopyControlled(m, player)) return E_INVALID_CARD;              // Number 52 : « You can only control 1 »
        com.ygocraft.engine.card.MonsterFrame frame = m.data.monster().frame();
        if (frame == com.ygocraft.engine.card.MonsterFrame.FUSION
                || frame == com.ygocraft.engine.card.MonsterFrame.SYNCHRO && summonProcedureOf(m.data) != null)   // Ultimaya Tzolkin
            return contactFusion(player, m, materialUids, wantedZone);
        if (frame != com.ygocraft.engine.card.MonsterFrame.SYNCHRO && frame != com.ygocraft.engine.card.MonsterFrame.XYZ
                && frame != com.ygocraft.engine.card.MonsterFrame.LINK) return E_INVALID_CARD;
        if (new HashSet<>(materialUids).size() != materialUids.size()) return E_MATERIALS;
        // « by discarding 1 "Rank-Up-Magic" » (Utopic Dragon) : la Magie à défausser est désignée avec le Matériel
        CardInstance discarded = !com.ygocraft.engine.summon.MaterialRules.xyzOnTopDiscards(m.data) ? null
                : rankUpSpells(player).stream().filter(c -> materialUids.contains(c.uid)).findFirst().orElse(null);
        List<CardInstance> mats = new ArrayList<>();
        for (int uid : materialUids) {
            if (discarded != null && uid == discarded.uid) continue;
            CardInstance c = state.card(uid);
            boolean fromHand = frame == com.ygocraft.engine.card.MonsterFrame.SYNCHRO && c != null && c.zone() == ZoneType.HAND
                    && c.controller() == player && c.data.isMonster();
            if (!fromHand && (c == null || c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || c.controller() != player
                    && !(frame == com.ygocraft.engine.card.MonsterFrame.SYNCHRO && lentTo(c, player)))) return E_MATERIALS;
            mats.add(c);
        }
        if (frame == com.ygocraft.engine.card.MonsterFrame.XYZ && mats.stream().anyMatch(CardInstance::isToken)) return E_MATERIALS;
        if (frame == com.ygocraft.engine.card.MonsterFrame.SYNCHRO && (noSynchroTurn[player] == state.turnNumber() || synchroNameUsed(m, player)
                || !synchroPlacesOk(m, mats))) return E_MATERIALS;
        List<CardData> data = mats.stream().map(c -> c.data).toList();
        boolean ok = switch (frame) {
            case SYNCHRO -> state.turnNumber() > noSynchroXyzUntil && !ruleActive(EffectParts.RestrictionKind.NO_SYNCHRO_SUMMONS) && synchroFits(m, mats);   // Discord
            case XYZ -> !xyzBarred(player) && summonConditionMet(m, player) && (xyzFits(m, mats) || xyzOnTop(m, mats));
            default -> com.ygocraft.engine.summon.MaterialRules.link(m.data, data);
        };
        if (frame == com.ygocraft.engine.card.MonsterFrame.XYZ && com.ygocraft.engine.summon.MaterialRules.xyzOnTopDiscards(m.data)
                && (discarded != null) != xyzOnTop(m, mats)) ok = false;
        if (!ok) return E_MATERIALS;
        List<Integer> zones = com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, player, m.data, m.isFaceUp(), new HashSet<>(materialUids));
        if (zones.isEmpty()) return E_NO_ZONE;
        int zone = zones.contains(wantedZone) ? wantedZone : zones.getFirst();

        SummonType type = switch (frame) {
            case SYNCHRO -> SummonType.SYNCHRO;
            case XYZ -> SummonType.XYZ;
            default -> SummonType.LINK;
        };
        if (type == SummonType.XYZ) {
            if (discarded != null) new Ctx(m, player, List.of()).discard(discarded);
            if (com.ygocraft.engine.summon.MaterialRules.xyzOverDetaches(m.data) && mats.size() == 1
                    && xyzOverNow(m.data, mats.getFirst().data, mats.getFirst().rank())) {   // Number 21 : 1 Matériel détaché d'abord
                List<CardInstance> units = mats.getFirst().overlayUnits();
                if (units.size() > 1) {
                    pendingDetach = new Object[]{m.uid, mats.getFirst().uid, zone};
                    pendingSelect = new PendingDecision.SelectCards(player, "ygocraft.select.detach", units.stream().map(c -> c.uid).toList(),
                            units.stream().map(c -> c.data.id()).toList(), 1, 1);
                    return null;
                }
                new Ctx(m, player, List.of()).paying().detachMaterial(units.getFirst());
            }
            placeXyz(player, m, mats, zone);
        } else {
            List<EffectParts.RestrictionKind> granted = type == SummonType.SYNCHRO ? materialGrants(mats) : List.of();
            if (type == SummonType.SYNCHRO) noteSynchroAttributes(m, mats);
            boolean guarded = type == SummonType.SYNCHRO && materialProtects(mats, m);
            for (CardInstance c : mats) moveCard(c, ZoneType.GRAVEYARD, -1);
            if (type == SummonType.SYNCHRO) recordSynchroMaterials(m, mats);
            List<CardData> used = mats.stream().map(c -> c.data).toList();
            placeProcedureMonster(m, zone, player, type);
            noteMaterials(m, used);
            if (guarded) guardedSummons.put(m.uid, m.incarnation());
            if (type == SummonType.SYNCHRO) {
                synchroSummoned.put(m.uid, m.incarnation());
                applySynchroGrants(m, player, granted);
            }
        }
        askProcedurePosition(player, m);
        return null;
    }



    /** Invocation Xyz avec des matériels du Terrain (déjà validés). */
    private void placeXyz(int player, CardInstance m, List<CardInstance> mats, int zone) {
        placeXyz(player, m, mats, zone, false);
    }

    /** {@code rankUp} : les Matériels du monstre remplacé suivent, quel que soit le texte du nouveau (Rank-Up-Magic). */
    private void placeXyz(int player, CardInstance m, List<CardInstance> mats, int zone, boolean rankUp) {
        // les matériels quittent le terrain AVANT l'arrivée du Xyz, puis lui sont attachés
        List<CardInstance> held = new ArrayList<>();
        boolean guarded = materialProtects(mats, m);
        negatedMaterials.clear();
        mats.stream().filter(this::effectsNegated).forEach(c -> negatedMaterials.add(c.uid));
        boolean onTop = mats.size() == 1 && com.ygocraft.engine.summon.MaterialRules.xyzOnTop(m.data, mats.getFirst().data);   // Utopia Ray : les matériels du monstre remplacé suivent
        if (onTop) xyzOnTopUsed.add(xyzOnTopKey(m));
        // Xyz par-dessus un Xyz (Gaia Dragon) : ses Matériels passent au nouveau
        boolean transfer = rankUp || mats.size() == 1 && xyzOverNow(m.data, mats.getFirst().data, mats.getFirst().rank());
        for (CardInstance c : mats) {
            for (CardInstance u : List.copyOf(c.overlayUnits())) {
                if (!onTop && !transfer) moveCard(u, ZoneType.GRAVEYARD, -1);    // matériels d'un Xyz utilisé
                else if (transfer) held.add(u);
                else { state.moveCard(u, ZoneType.GRAVEYARD, u.owner, -1); held.add(u); }
            }
            onLeaveField(c);
        }
        for (CardInstance c : mats) { state.moveCard(c, ZoneType.GRAVEYARD, c.owner, -1); held.add(c); }
        List<CardData> used = mats.stream().map(c -> c.data).toList();
        placeProcedureMonster(m, zone, player, SummonType.XYZ);
        noteMaterials(m, used);
        if (guarded) guardedSummons.put(m.uid, m.incarnation());
        if (mats.size() == 1 && com.ygocraft.engine.summon.MaterialRules.xyzOverNamed(m.data, mats.getFirst().data))
            cardCounters.put(m.uid + ":" + EffectContext.XYZ_ON_TOP, new int[]{m.incarnation(), state.turnNumber()});   // Ptolemy M7
        for (CardInstance c : held) {
            state.moveCard(c, ZoneType.OVERLAY, player, m.uid);
            events.add(new DuelEvent.CardMoved(c.uid, ZoneType.MONSTER_ZONE, ZoneType.OVERLAY));
        }
    }

    private static final String NEGATED_BATTLE_PHASE = "~negated_battle_phase";

    private boolean spellTrapsLockedByAttacker(int player) {
        if (pendingAttack == null) return false;
        CardInstance a = state.card(pendingAttack[0]);
        return a != null && a.controller() != player && !effectsNegated(a)
                && hasOwnRule(a, EffectParts.RestrictionKind.LOCKS_SPELL_TRAPS_WHILE_ATTACKING);
    }

    /** L'attaquant en cours a utilisé Torapart comme matériel : {@code player} (son adversaire) n'active pas de Piège. */
    private boolean trapsLockedByAttacker(int player) {
        if (pendingAttack == null) return false;
        CardInstance a = state.card(pendingAttack[0]);
        if (a == null || a.controller() == player) return false;
        Integer summoned = synchroSummoned.get(a.uid);                       // Torapart
        return summoned != null && summoned == a.incarnation() && synchroMaterials.getOrDefault(a.uid, List.of()).stream()
                .map(m -> state.card(m[0])).anyMatch(m -> m != null
                && m.data.text().contains("your opponent cannot activate Trap Cards until the end of the Damage Step"));
    }

    private boolean lentTo(CardInstance c, int player) {
        int[] l = lentMaterials.get(c.uid);
        return l != null && l[0] == c.incarnation() && l[1] == state.turnNumber() && l[2] == player;
    }

    /** Matériels sur le Terrain, sauf avec un Eccentric Boy : exactement lui et 1 monstre de la main. */
    private boolean handNonTuner(CardInstance tuner, CardInstance h, CardInstance synchro) {
        return tuner.zone() == ZoneType.MONSTER_ZONE && h.data.isMonster() && !h.data.monster().isTuner() && !effectsNegated(tuner)
                && ownRuleAllows(tuner, EffectParts.RestrictionKind.SYNCHRO_NON_TUNERS_FROM_HAND, synchro)
                && ownRuleAllows(tuner, EffectParts.RestrictionKind.SYNCHRO_NON_TUNERS_FROM_HAND, h);
    }

    private boolean synchroPlacesOk(CardInstance synchro, List<CardInstance> mats) {
        for (Object[] f : floatingRestrictions)                       // Phonon Pulse Dragon : lui seul parmi les Matériels
            if (f[1] == EffectParts.RestrictionKind.NO_SPECIAL_SUMMON_EXCEPT_SYNCHRO_USING && (int) f[0] >= state.turnNumber()
                    && !mats.isEmpty() && (int) f[4] == mats.getFirst().controller() && mats.stream().noneMatch(c -> c.zone() == ZoneType.MONSTER_ZONE
                    && ((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], (int) f[4], List.of()), c))) return false;
        if (mats.stream().anyMatch(c -> marked(noSynchroMaterial, c) || restricted(c, EffectParts.RestrictionKind.CANNOT_BE_SYNCHRO_MATERIAL))) return false;
        if (mats.stream().anyMatch(c -> hasOwnRule(c, EffectParts.RestrictionKind.SYNCHRO_MATERIAL_ONLY_FOR)
                && !ownRuleAllows(c, EffectParts.RestrictionKind.SYNCHRO_MATERIAL_ONLY_FOR, synchro))) return false;
        if (mats.stream().anyMatch(c -> {                                        // Steam the Cloak : les autres Matériels d'un archétype
            Object[] o = synchroOthersMustBe.get(c.uid);
            return o != null && (int) o[0] == c.incarnation() && mats.stream().anyMatch(m -> m != c && !com.ygocraft.engine.effect.Filters.isArchetype(m, (String) o[1])); })) return false;
        if (mats.stream().anyMatch(c -> {                                        // Vylon Element : Synchro d'un archétype seulement
            Object[] o = synchroOnlyFor.get(c.uid);
            return o != null && (int) o[0] == c.incarnation() && !com.ygocraft.engine.effect.Filters.isArchetype(synchro, (String) o[1]); })) return false;
        if (synchro.data.monster().race() != com.ygocraft.engine.card.MonsterRace.ZOMBIE && mats.stream().anyMatch(c -> {
            int[] z = cardCounters.get(c.uid + ":" + ZOMBIE_SYNCHRO_ONLY);
            return z != null && z[0] == c.incarnation() && z[1] == state.turnNumber(); })) return false;
        long hand = mats.stream().filter(c -> c.zone() == ZoneType.HAND).count();
        CardInstance partner = mats.stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE && needsHandPartner(c)).findFirst().orElse(null);
        int need = partner != null && hasOwnRule(partner, EffectParts.RestrictionKind.TWO_SYNCHRO_PARTNERS_FROM_HAND) ? 2 : 1;
        return partner == null ? hand == 0 || hand == 1 && mats.stream().anyMatch(this::allowsHandMaterial) || mats.stream().anyMatch(t -> mats.stream()
                .allMatch(h -> h.zone() != ZoneType.HAND || handNonTuner(t, h, synchro))) : mats.size() == need + 1 && hand == need
                && mats.stream().allMatch(h -> h.zone() != ZoneType.HAND || handPartnerOf(partner, h));
    }

    /** L'attaquant désigné par Force Resonator attaque : son adversaire ne cible aucun monstre. */
    private boolean targetingLocked(int player) {
        if (pendingAttack == null || targetingLocks.isEmpty()) return false;
        CardInstance a = state.card(pendingAttack[0]);
        if (a == null || a.controller() == player) return false;
        int[] lock = targetingLocks.get(a.uid);
        return lock != null && lock[0] == a.incarnation() && lock[1] == state.turnNumber();
    }

    private boolean allowsHandMaterial(CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && hasOwnRule(c, EffectParts.RestrictionKind.SYNCHRO_OPTIONAL_HAND_PARTNER)
                && ownRuleAllows(c, EffectParts.RestrictionKind.SYNCHRO_OPTIONAL_HAND_PARTNER, c);
    }

    private boolean needsHandPartner(CardInstance c) {
        return hasOwnRule(c, EffectParts.RestrictionKind.SYNCHRO_HAND_PARTNER) || hasOwnRule(c, EffectParts.RestrictionKind.SYNCHRO_PARTNER_FROM_HAND)
                || hasOwnRule(c, EffectParts.RestrictionKind.TWO_SYNCHRO_PARTNERS_FROM_HAND);
    }

    private boolean handPartnerOf(CardInstance field, CardInstance hand) {
        for (var k : List.of(EffectParts.RestrictionKind.SYNCHRO_PARTNER_FROM_HAND, EffectParts.RestrictionKind.TWO_SYNCHRO_PARTNERS_FROM_HAND))
            if (hasOwnRule(field, k)) return ownRuleAllows(field, k, hand);
        return true;
    }

    /** Effets que les Matériels donnent au Synchro (relevés avant qu'ils quittent le Terrain). */
    private List<EffectParts.RestrictionKind> materialGrants(List<CardInstance> mats) {
        for (CardInstance c : mats)                                             // Nobledragon Magician : au-dessous du Deck
            if (hasOwnRule(c, EffectParts.RestrictionKind.SYNCHRO_MATERIAL_TO_BOTTOM_UNLESS) && !mats.stream()
                    .allMatch(o -> o == c || ownRuleAllows(c, EffectParts.RestrictionKind.SYNCHRO_MATERIAL_TO_BOTTOM_UNLESS, o)))
                bottomOnLeave.put(c.uid, c.incarnation());
        for (CardInstance c : mats)                                             // Lady of the Lake : relevé avant qu'ils partent
            if (c.zone().isOnField() && !effectsNegated(c) && hasOwnRule(c, EffectParts.RestrictionKind.BANISHED_AS_SYNCHRO_MATERIAL))
                banishOnLeave.put(c.uid, c.incarnation());
        List<EffectParts.RestrictionKind> out = new ArrayList<>();
        for (CardInstance c : mats)
            for (EffectParts.RestrictionKind k : List.of(EffectParts.RestrictionKind.SYNCHRO_BONUS_ATK_300,
                    EffectParts.RestrictionKind.SYNCHRO_GUARD, EffectParts.RestrictionKind.SYNCHRO_HAND_PARTNER,
                    EffectParts.RestrictionKind.SYNCHRO_PIERCING, EffectParts.RestrictionKind.SYNCHRO_SILENCES,
                    EffectParts.RestrictionKind.SYNCHRO_BONUS_500, EffectParts.RestrictionKind.SYNCHRO_BATTLE_GUARD,
                    EffectParts.RestrictionKind.SYNCHRO_TRAP_IMMUNE, EffectParts.RestrictionKind.SYNCHRO_SPELL_IMMUNE,
                    EffectParts.RestrictionKind.SYNCHRO_CONTROL_LOCKED, EffectParts.RestrictionKind.SYNCHRO_UNNEGATABLE))
                if (c.zone() == ZoneType.MONSTER_ZONE && !effectsNegated(c) && hasOwnRule(c, k)) out.add(k);
        return out;
    }

    private void applySynchroGrants(CardInstance m, int player, List<EffectParts.RestrictionKind> granted) {
        synchroDoneTurn[player] = state.turnNumber();
        if (hasOwnRule(m, EffectParts.RestrictionKind.NO_ACTIVATIONS_ON_ITS_SYNCHRO_SUMMON) && !effectsNegated(m)) mutedPlayer = MUTE_ALL;   // Star Eater
        for (EffectParts.RestrictionKind k : granted) switch (k) {
            case SYNCHRO_UNNEGATABLE -> guardedSummons.put(m.uid, m.incarnation());
            case SYNCHRO_BONUS_ATK_300 -> new Ctx(m, player, List.of()).modifyStats(m, 300, 0);
            case SYNCHRO_GUARD -> synchroGuards.put(m.uid, new int[]{m.incarnation(), -1, 400});
            case SYNCHRO_PIERCING -> synchroPiercing.put(m.uid, m.incarnation());
            case SYNCHRO_BONUS_500 -> new Ctx(m, player, List.of()).modifyStats(m, 500, 500);
            case SYNCHRO_BATTLE_GUARD -> grantMaterialRule(m, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE);
            case SYNCHRO_TRAP_IMMUNE -> grantMaterialRule(m, EffectParts.RestrictionKind.UNAFFECTED_BY_TRAPS);
            case SYNCHRO_SPELL_IMMUNE -> grantMaterialRule(m, EffectParts.RestrictionKind.UNAFFECTED_BY_SPELLS);
            case SYNCHRO_CONTROL_LOCKED -> grantMaterialRule(m, EffectParts.RestrictionKind.CONTROL_LOCKED);
            case SYNCHRO_SILENCES -> mutedPlayer = mutedPlayer == MUTE_ALL ? MUTE_ALL : DuelState.opponentOf(player);
            default -> {
                negatedVictims.put(m.uid, m.incarnation());
                banishOnLeave.put(m.uid, m.incarnation());
            }
        }
    }

    private void grantMaterialRule(CardInstance m, EffectParts.RestrictionKind kind) {
        var e = materialRules.get(m.uid);
        if (e == null || e.getKey() != m.incarnation()) {
            e = Map.entry(m.incarnation(), java.util.EnumSet.noneOf(EffectParts.RestrictionKind.class));
            materialRules.put(m.uid, e);
        }
        e.getValue().add(kind);
    }

    private boolean materialRule(CardInstance c, EffectParts.RestrictionKind kind) {
        if (materialRules.isEmpty()) return false;
        var e = materialRules.get(c.uid);
        return e != null && e.getKey() == c.incarnation() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && e.getValue().contains(kind);
    }

    private final Map<Integer, Integer> synchroKinds = new HashMap<>();   // uid du Synchro → natures des non-Syntoniseurs

    private void recordSynchroMaterials(CardInstance synchro, List<CardInstance> mats) {
        int kinds = 0;                                                      // Metaphys Horus
        for (CardInstance c : mats) {
            boolean monster = c.data.isMonster();                           // sinon Piège-Monstre : Normal ou à Effet selon son texte
            if (monster && c.data.monster().isTuner()) continue;
            boolean normal = c.data.isNormalMonster() || c.isDormantGemini() || c.isToken()
                    || !monster && !c.data.text().contains("Effect Monster");
            kinds |= (normal ? EffectContext.MATERIAL_NORMAL : EffectContext.MATERIAL_EFFECT)
                    | (monster && c.data.monster().isPendulum() ? EffectContext.MATERIAL_PENDULUM : 0);
        }
        synchroKinds.put(synchro.uid, kinds);                               // validité : synchroSummoned
        synchroMaterials.put(synchro.uid, mats.stream().map(c -> new int[]{c.uid, state.card(c.uid) == null ? -1 : state.card(c.uid).incarnation()}).toList());
    }

    /** G.B. Hunter : une carte sur le Terrain ne retourne ni dans le Deck ni dans l'Extra Deck. */
    private boolean stuckOnField(CardInstance c) {
        return c.zone().isOnField() && ruleActive(EffectParts.RestrictionKind.CANNOT_RETURN_TO_DECK);
    }

    private int counter(CardInstance c, String key) {
        if (cardCounters.isEmpty()) return 0;
        int[] v = cardCounters.get(c.uid + ":" + key);
        return v == null || v[0] != c.incarnation() ? 0 : v[1];
    }

    private boolean synchroFits(CardInstance m, List<CardInstance> mats) {
        if (mats.stream().anyMatch(c -> counter(c, EffectContext.NO_SYNCHRO_COUNTER) == state.turnNumber())) return false;
        List<Integer> levels = mats.stream().map(c -> synchroLevel(c, m)).collect(java.util.stream.Collectors.toList());
        List<CardInstance> either = mats.stream()                       // « can treat it as a non-Tuner monster » (Phantom King Hydride)
                .filter(c -> c.zone() == ZoneType.MONSTER_ZONE && !effectsNegated(c) && hasOwnRule(c, EffectParts.RestrictionKind.MAY_BE_NON_TUNER)).toList();
        for (int mask = 0; mask < 1 << either.size(); mask++) {
            Set<Integer> asNonTuner = new HashSet<>();
            for (int i = 0; i < either.size(); i++) if ((mask & 1 << i) != 0) asNonTuner.add(either.get(i).uid);
            if (synchroFits(m, mats, levels, 0, asNonTuner)) return true;
        }
        return false;
    }

    /**
     * Bots : un ensemble accepté quand le hasard n'en trouverait pas (« tous les monstres d'un Attribut », Black Luster
     * Soldier - Envoy of the Evening Twilight) : les candidats d'un même Attribut ; null s'il n'y en a pas.
     */
    public List<Integer> pendingSuggestedSelection() {
        if (pendingBanishProcedureUid < 0 || !(pendingSelect instanceof PendingDecision.SelectCards s)) return null;
        for (var a : com.ygocraft.engine.card.Attribute.values()) {
            List<Integer> set = s.candidates().stream().filter(u -> state.card(u).data.isMonster()
                    && state.card(u).data.monster().attribute() == a).toList();
            if (!set.isEmpty() && set.size() >= s.min() && set.size() <= s.max() && pendingTargetsAllowed(set)) return set;
        }
        return null;
    }

    /** Bots : ces cibles conviennent-elles au choix « après le coût » en cours (règle d'ensemble) ? Vrai hors de ce choix. */
    public boolean pendingTargetsAllowed(List<Integer> uids) {
        if (pendingBanishProcedureUid >= 0) {                 // « un de chaque » (The Atmosphere) : mêmes règles qu'à la réponse
            CardInstance m = state.card(pendingBanishProcedureUid);
            var proc = summonProcedureOf(m.data);
            return procedureSelectionAllowed(m, m.controller(), proc, uids);
        }
        if (pendingAfterCost == null) return true;
        CardInstance c = (CardInstance) pendingAfterCost[0];
        EffectDefinition e = (EffectDefinition) pendingAfterCost[1];
        Ctx after = new Ctx(c, pendingAfterCost.length > 6 ? (int) pendingAfterCost[6] : c.controller(), List.of());
        after.costValue = (int) pendingAfterCost[2];
        return e.targeting().now(after).setAllowed(after, uids.stream().map(state::card).toList());
    }

    /** Road Synchron : « reduce this card's Level by 2 » pour certaines Invocations Synchro. */
    private int synchroLevel(CardInstance material, CardInstance synchro) {
        int treated = counter(material, EffectContext.SYNCHRO_LEVEL_COUNTER + state.turnNumber());   // Mirror Resonator
        int level = treated > 0 ? treated : effectiveLevel(material);
        return ownRuleAllows(material, EffectParts.RestrictionKind.SYNCHRO_LEVEL_MINUS_TWO, synchro) ? Math.max(1, level - 2) : level;
    }

    private com.ygocraft.engine.card.CardData withSynchroRace(com.ygocraft.engine.card.CardData d, List<CardInstance> mats) {
        for (CardInstance c : mats) {
            int n = counter(c, EffectContext.SYNCHRO_RACE_COUNTER + state.turnNumber());
            if (n > 0) return d.withRace(com.ygocraft.engine.card.MonsterRace.values()[n - 1]);
        }
        return d;
    }

    /** Essaie chaque Niveau possible des matériels « peut être traité comme Niveau 2 » (Tuningware). */
    private boolean synchroFits(CardInstance m, List<CardInstance> mats, List<Integer> levels, int from, Set<Integer> asNonTuner) {
        if (com.ygocraft.engine.summon.MaterialRules.synchro(m.data, mats.stream().map(c -> withSynchroRace(c.data.withName(com.ygocraft.engine.effect.Filters.nameOf(c)), mats)).toList(), levels,
                mats.stream().map(c -> !asNonTuner.contains(c.uid) && (c.data.monster().isTuner()
                        || restricted(c, EffectParts.RestrictionKind.TREATED_AS_TUNER) || counter(c, EffectContext.TUNER_COUNTER) > 0)).toList(),
                (i, need) -> need.equals("Normal") && mats.get(i).isNormalMonster() || java.util.Arrays.stream(com.ygocraft.engine.card.Attribute.values())
                        .anyMatch(a -> a.name().equals(need) && new Ctx(mats.get(i), mats.get(i).controller(), List.of()).hasAttribute(mats.get(i), a))))
            return true;
        for (int i = from; i < mats.size(); i++) {
            if (!restricted(mats.get(i), EffectParts.RestrictionKind.MAY_BE_LEVEL_2_FOR_SYNCHRO)) continue;
            int was = levels.set(i, 2);
            boolean fits = synchroFits(m, mats, levels, i + 1, asNonTuner);
            levels.set(i, was);
            if (fits) return true;
        }
        return false;
    }

    /** Invocations Synchro possibles maintenant (bots, tests) : un choix de matériels par ligne ; rien est modifié. */
    public List<Action.ProcedureSummon> xyzOptions(int player) {
        List<Action.ProcedureSummon> out = new ArrayList<>();
        if (requireOpenMainPhase(player) != null || summonForbidden(true, player) || xyzBarred(player)) return out;
        List<CardInstance> pool = state.player(player).monsters().stream().filter(c -> c.isFaceUp() && !c.isToken()).toList();
        for (CardInstance m : state.player(player).extraDeck()) {
            if (!m.data.isMonster() || m.data.monster().frame() != com.ygocraft.engine.card.MonsterFrame.XYZ
                    || prohibited(m) || summonBlocked(m, player) || warlordsForbid(m, player) || uniqueCopyControlled(m, player)) continue;
            for (int mask = 1; mask < 1 << pool.size(); mask++) {
                List<CardInstance> mats = new ArrayList<>();
                for (int i = 0; i < pool.size(); i++) if ((mask & 1 << i) != 0) mats.add(pool.get(i));
                if (!xyzFits(m, mats) && !xyzOnTop(m, mats)) continue;
                Set<Integer> uids = mats.stream().map(c -> c.uid).collect(java.util.stream.Collectors.toSet());
                if (com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, player, m.data, m.isFaceUp(), uids).isEmpty()) continue;
                List<Integer> chosen = mats.stream().map(c -> c.uid).toList();
                if (com.ygocraft.engine.summon.MaterialRules.xyzOnTopDiscards(m.data) && xyzOnTop(m, mats))
                    rankUpSpells(player).forEach(s -> out.add(new Action.ProcedureSummon(m.uid,
                            java.util.stream.Stream.concat(chosen.stream(), java.util.stream.Stream.of(s.uid)).toList(), Action.ANY_ZONE)));
                else out.add(new Action.ProcedureSummon(m.uid, chosen, Action.ANY_ZONE));
            }
        }
        return out;
    }

    /** « You can also Xyz Summon this card by using a "X" you control as the Xyz Material » (Number C39: Utopia Ray). */
    private boolean xyzOnTop(CardInstance m, List<CardInstance> mats) {
        if (mats.size() != 1 || !com.ygocraft.engine.summon.MaterialRules.xyzOnTop(m.data, mats.getFirst().data)) return false;
        if (xyzOnTopSpent(m)) return false;
        return (!com.ygocraft.engine.summon.MaterialRules.xyzOnTopDiscards(m.data) || !rankUpSpells(m.owner).isEmpty())
                && xyzUsable(mats) && xyzMaterialsAllowed(m, mats);
    }

    private final Set<String> xyzOnTopUsed = new HashSet<>();      // « Once per turn, you can also Xyz Summon … » : joueur:nom:tour

    private String xyzOnTopKey(CardInstance m) { return m.owner + ":" + m.data.name() + ":" + state.turnNumber(); }

    private boolean xyzOnTopSpent(CardInstance m) {
        return m.data.text().contains("Once per turn, you can also Xyz Summon") && xyzOnTopUsed.contains(xyzOnTopKey(m));
    }

    /** « by discarding 1 "Rank-Up-Magic" Spell Card » (Number 99: Utopic Dragon). */
    private List<CardInstance> rankUpSpells(int player) {
        return state.player(player).hand().stream().filter(c -> c.data.isSpell() && c.data.name().contains("Rank-Up-Magic")).toList();
    }

    /** Xyz Remora : « cannot be used as Xyz Material, except for the Xyz Summon of a WATER monster ». */
    private boolean xyzMaterialsAllowed(CardInstance xyz, List<CardInstance> mats) {
        return mats.stream().allMatch(c -> {
            if (mats.size() < 3 && hasOwnRule(c, EffectParts.RestrictionKind.XYZ_MATERIAL_NEEDS_THREE)) return false;   // Star Seraph Sovereignty
            if (hasOwnRule(c, EffectParts.RestrictionKind.XYZ_MATERIAL_ONLY_FOR) && !ownRuleAllows(c, EffectParts.RestrictionKind.XYZ_MATERIAL_ONLY_FOR, xyz)) return false;
            Object[] o = xyzOnlyFor.get(c.uid);
            return o == null || (int) o[0] != c.incarnation() || permits(o[1], xyz.data);
        });
    }

    @SuppressWarnings("unchecked")
    private static boolean permits(Object only, com.ygocraft.engine.card.CardData xyz) {
        return ((java.util.function.Predicate<com.ygocraft.engine.card.CardData>) only).test(xyz);
    }

    /** Flying "C" : son contrôleur ne peut pas Invoquer Xyz. */
    private static final String RITUAL_FUSION_KEY = "~ritual_fusion";
    private int noSynchroXyzUntil = -1;   // Grisaille Prison

    private void noteSummonKind(CardInstance m, SummonType type) {
        if (type == SummonType.RITUAL || type == SummonType.FUSION)
            cardCounters.put(m.uid + ":" + RITUAL_FUSION_KEY, new int[]{m.incarnation(), 1});
        if (type == SummonType.XYZ)
            cardCounters.put(m.uid + ":" + EffectContext.XYZ_SUMMONED, new int[]{m.incarnation(), 1});
    }

    private boolean xyzBarred(int player) { return xyzBarred(player, resolving == null ? null : resolving.source()); }

    private boolean xyzBarred(int player, CardInstance by) {
        boolean rankUp = by != null && by.data.isSpell() && by.data.name().contains("Rank-Up-Magic") && by.controller() == player;
        return !rankUp && floatingRestrictions.stream().anyMatch(f -> f[1] == EffectParts.RestrictionKind.CANNOT_XYZ_SUMMON_EXCEPT_RANK_UP
                && (int) f[4] == player && (int) f[0] >= state.turnNumber()) || state.turnNumber() <= noSynchroXyzUntil || state.player(player).monsters().stream().anyMatch(c -> c.isFaceUp() && !effectsNegated(c)
                && hasOwnRule(c, EffectParts.RestrictionKind.CONTROLLER_CANNOT_XYZ_SUMMON));
    }

    private boolean xyzOverNow(CardData xyz, CardData material, int rank) {
        return (state.phase() == Phase.MAIN2 || !com.ygocraft.engine.summon.MaterialRules.onlyInMainPhase2(xyz))
                && com.ygocraft.engine.summon.MaterialRules.xyzOver(xyz, material, rank);
    }

    private boolean xyzUsable(List<CardInstance> mats) {
        return mats.stream().noneMatch(c -> restricted(c, EffectParts.RestrictionKind.CANNOT_BE_XYZ_MATERIAL));   // Elfuria
    }

    private final Map<Integer, int[]> rankAsLevel = new HashMap<>();      // Xiangke Magician : uid → {incarnation, tour}

    private int xyzLevelOf(CardInstance c) {
        int[] r = rankAsLevel.get(c.uid);
        return r != null && r[0] == c.incarnation() && r[1] == state.turnNumber() ? c.rank() : effectiveLevel(c);
    }

    private boolean xyzFits(CardInstance m, List<CardInstance> mats) {
        if (!xyzUsable(mats) || rankUpOnlyFrom(m.data) != null) return false;
        if (!xyzMaterialsAllowed(m, mats)) return false;
        if (mats.size() == 1 && xyzOverNow(m.data, mats.getFirst().data, mats.getFirst().rank())
                && (!com.ygocraft.engine.summon.MaterialRules.xyzOverDetaches(m.data) || !mats.getFirst().overlayUnits().isEmpty())) return true;
        var line = com.ygocraft.engine.summon.MaterialRules.xyzLine(m.data);
        if (line != null && line.qualifier().equals(com.ygocraft.engine.summon.MaterialRules.SAME_RANK_QUALIFIER))
            return com.ygocraft.engine.summon.MaterialRules.xyz(m.data, mats.stream().map(c -> c.data).toList(),
                    mats.stream().map(CardInstance::rank).toList());
        return xyzLevels(m, mats, new ArrayList<>(mats.stream().map(this::xyzLevelOf).toList()), 0);
    }

    /** Les Niveaux actuels ; Star Drawing peut aussi compter comme Niveau 5. */
    private boolean xyzLevels(CardInstance m, List<CardInstance> mats, List<Integer> levels, int from) {
        if (from == mats.size())
            return com.ygocraft.engine.summon.MaterialRules.xyz(m.data, mats.stream().map(c -> c.data).toList(), levels);
        if (xyzLevels(m, mats, levels, from + 1)) return true;
        CardInstance c = mats.get(from);
        boolean own = hasOwnRule(c, EffectParts.RestrictionKind.MAY_BE_LEVEL_5_FOR_XYZ) && !effectsNegated(c);
        if (!own && !(mats.size() >= 3 && restricted(c, EffectParts.RestrictionKind.LEVEL_5_FOR_XYZ_OF_THREE))) return false;
        int was = levels.set(from, 5);
        boolean ok = xyzLevels(m, mats, levels, from + 1);
        levels.set(from, was);
        return ok;
    }

    public List<Action.ProcedureSummon> synchroOptions(int player) {
        List<Action.ProcedureSummon> out = new ArrayList<>();
        if (requireOpenMainPhase(player) != null) return out;
        for (CardInstance m : state.player(player).extraDeck())
            for (List<CardInstance> mats : synchroSets(player, m))
                out.add(new Action.ProcedureSummon(m.uid, mats.stream().map(c -> c.uid).toList(), Action.ANY_ZONE));
        return out;
    }

    private List<List<CardInstance>> synchroSets(int player, CardInstance m) {
        List<List<CardInstance>> out = new ArrayList<>();
        if (!m.data.isMonster() || m.data.monster().frame() != com.ygocraft.engine.card.MonsterFrame.SYNCHRO
                || prohibited(m) || summonBlocked(m, player) || summonForbidden(true, player) || warlordsForbid(m, player)
                || ruleActive(EffectParts.RestrictionKind.NO_SYNCHRO_SUMMONS) || noSynchroTurn[player] == state.turnNumber() || state.turnNumber() <= noSynchroXyzUntil || synchroNameUsed(m, player)) return out;
        List<CardInstance> field = new ArrayList<>(state.player(player).monsters().stream().filter(CardInstance::isFaceUp).toList());
        state.player(1 - player).monsters().stream().filter(c -> c.isFaceUp() && lentTo(c, player)).forEach(field::add);
        // Eccentric Boy : jamais avec le Terrain, seulement avec 1 monstre de la main
        for (CardInstance boy : List.copyOf(field)) {
            if (!needsHandPartner(boy)) continue;
            field.remove(boy);
            List<CardInstance> hand = state.player(player).hand().stream().filter(h -> h.data.isMonster() && handPartnerOf(boy, h)).toList();
            if (!hasOwnRule(boy, EffectParts.RestrictionKind.TWO_SYNCHRO_PARTNERS_FROM_HAND))
                for (CardInstance h : hand) addSynchroSet(player, m, List.of(boy, h), out);
            else
                for (int i = 0; i < hand.size(); i++)
                    for (int j = i + 1; j < hand.size(); j++) addSynchroSet(player, m, List.of(boy, hand.get(i), hand.get(j)), out);
        }
        List<CardInstance> pool = new ArrayList<>(field);
        for (CardInstance h : state.player(player).hand())                                       // T.G. Cyber Magician
            if (field.stream().anyMatch(t -> handNonTuner(t, h, m)) || h.data.isMonster() && field.stream().anyMatch(this::allowsHandMaterial)) pool.add(h);
        for (int mask = 3; mask < 1 << pool.size(); mask++) {
            List<CardInstance> mats = new ArrayList<>();
            for (int i = 0; i < pool.size(); i++) if ((mask & 1 << i) != 0) mats.add(pool.get(i));
            if (mats.size() >= 2) addSynchroSet(player, m, mats, out);
        }
        return out;
    }

    private void addSynchroSet(int player, CardInstance m, List<CardInstance> mats, List<List<CardInstance>> out) {
        if (!synchroPlacesOk(m, mats) || !synchroFits(m, mats)) return;
        Set<Integer> uids = mats.stream().map(c -> c.uid).collect(java.util.stream.Collectors.toSet());
        if (!com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, player, m.data, m.isFaceUp(), uids).isEmpty()) out.add(mats);
    }

    /**
     * « Must first be Special Summoned (from your Extra Deck) by banishing the above cards you control. (You do not use
     * "Polymerization".) » (XYZ-Dragon Cannon…) : procédure déclarée par le script ({@code summonProcedure}) ; les matériels
     * sont bannis, la Fusion arrive Invoquée correctement (elle pourra ensuite revenir du Cimetière si ses règles le permettent).
     */
    private String contactFusion(int player, CardInstance m, List<Integer> materialUids, int wantedZone) {
        EffectParts.SummonProcedure proc = summonProcedureOf(m.data);
        if (proc == null || proc.materials() == null) return E_INVALID_CARD;
        if (new HashSet<>(materialUids).size() != materialUids.size()) return E_MATERIALS;
        Ctx ctx = new Ctx(m, player, List.of());
        List<CardInstance> mats = new ArrayList<>();
        boolean either = hasOwnRule(m, EffectParts.RestrictionKind.CONTACT_SENDS_FROM_EITHER_FIELD);
        for (int uid : materialUids) {
            CardInstance c = state.card(uid);
            // « cards you control » : aussi une Union équipée (W-Wing Catapult sur V-Tiger Jet) ; « either field » : adverses face recto
            if (c == null || c.zone() != ZoneType.MONSTER_ZONE && !ctx.isUnionEquipped(c)
                    || c.controller() != player && !(either && c.isFaceUp())) return E_MATERIALS;
            if (com.ygocraft.engine.summon.MaterialRules.neverFusionMaterial(c.data)) return E_MATERIALS;   // Tygerius
            if (!com.ygocraft.engine.summon.MaterialRules.allowedAsMaterialFor(m.data, c.data)) return E_MATERIALS;   // Luster Pendulum
            if (restricted(c, EffectParts.RestrictionKind.CANNOT_BE_FUSION_MATERIAL)) return E_MATERIALS;   // Magicalized Duston Mop
            mats.add(c);
        }
        if (!proc.materials().test(ctx, mats)) return E_MATERIALS;
        List<Integer> zones = com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, player, m.data, m.isFaceUp(), new HashSet<>(materialUids));
        if (zones.isEmpty()) return E_NO_ZONE;
        int zone = zones.contains(wantedZone) ? wantedZone : zones.getFirst();
        if (hasOwnRule(m, EffectParts.RestrictionKind.CONTACT_MATERIALS_TO_DECK)) {                             // Aqua Neos
            if (mats.stream().anyMatch(this::stuckOnField)) return E_MATERIALS;
            Ctx paying = new Ctx(m, player, List.of()).paying();
            mats.forEach(paying::sendToDeckBottom);
            mats.stream().map(c -> c.owner).distinct().forEach(paying::shuffleDeck);
        } else if (hasOwnRule(m, EffectParts.RestrictionKind.CONTACT_MATERIALS_TRIBUTED)) {                 // Beast-Eyes Pendulum Dragon
            Ctx paying = new Ctx(m, player, List.of()).paying();
            if (mats.stream().anyMatch(c -> !paying.canBeTributed(c))) return E_MATERIALS;
            mats.forEach(paying::tribute);
        } else if (proc.sends() ? mats.stream().anyMatch(c -> !ctx.canReachGraveyard(c)) : !either && banishForbidden(player)) return E_MATERIALS;
        else for (CardInstance c : mats) moveCard(c, either || proc.sends() ? ZoneType.GRAVEYARD : ZoneType.BANISHED, -1);
        List<CardData> used = mats.stream().map(c -> c.data).toList();
        placeProcedureMonster(m, zone, player, SummonType.SPECIAL);
        noteMaterials(m, used);
        if (either) cardCounters.put(m.uid + ":contact_materials", new int[]{m.incarnation(), mats.size()});
        askProcedurePosition(player, m);
        return null;
    }

    /** Après une Invocation par procédure : position Attaque / Défense au choix (Lien : toujours Attaque), puis fenêtre. */
    private void askProcedurePosition(int player, CardInstance m) {
        EffectParts.SummonProcedure proc = summonProcedureOf(m.data);
        if (hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_IN_DEFENSE)) {
            m.setPosition(BattlePosition.FACE_UP_DEFENSE);
            openResponseWindow("summon:" + m.uid);
            return;
        }
        if (m.data.monster().isLink() || proc != null && proc.attackOnly()) { openResponseWindow("summon:" + m.uid); return; }
        pendingPositionUid = m.uid;
        // la fenêtre de réponse s'ouvrira après le choix de la position (autre action) : l'Invocation doit rester « ce qui
        // vient de se passer » (Solemn Judgment, Horn of Heaven, Royal Oppression)
        procedureSummonEvents = events.stream().filter(ev -> ev instanceof DuelEvent.Summoned).toList();
        pendingSelect = PendingDecision.SelectCards.option(player, "ygocraft.select.position",
                List.of("ygocraft.option.attack", "ygocraft.option.defense"));
    }
    /** Procédure d'Invocation Spéciale d'un monstre « Cannot be Normal Summoned » depuis la main (ex. Gate Guardian). */
    private String handProcedure(int player, CardInstance m, List<Integer> materialUids) {
        EffectParts.SummonProcedure proc = summonProcedureOf(m.data);
        if (m.controller() != player || proc == null || proc.materials() == null) return E_INVALID_CARD;
        if (prohibited(m)) return E_PROHIBITED;
        if (summonBlocked(m, player)) return E_SUMMON_FORBIDDEN;
        if (summonForbidden(true, player)) return E_SUMMON_FORBIDDEN;
        if (!summonConditionMet(m, player)) return E_SUMMON_FORBIDDEN;           // Guardian Grarl
        boolean theirs0 = proc.toOpponentField() && !(proc.materials() instanceof EffectParts.OwnFieldOrTribute && materialUids.isEmpty());
        if (uniqueCopyControlled(m, theirs0 ? DuelState.opponentOf(player) : player,
                theirs0 && materialUids.size() == 1 ? state.card(materialUids.getFirst()) : null)) return E_INVALID_CARD;   // Alien Overlord, Kaiju
        if (proc.banishCount() > 0) return banishingProcedure(player, m, proc, false);
        boolean sends = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_ALSO_FROM_DECK), fromDeck = m.zone() == ZoneType.DECK;
        boolean deckOnly = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_ONLY_FROM_DECK);
        if (deckOnly && !fromDeck) return E_INVALID_CARD;
        if ((sends || deckOnly) && materialUids.isEmpty()) return askProcedurePair(player, m);
        if (new HashSet<>(materialUids).size() != materialUids.size()) return E_MATERIALS;
        int side = theirs0 ? DuelState.opponentOf(player) : player;   // Lava Golem : Terrain adverse
        if (warlordsForbid(m, side)) return E_SUMMON_FORBIDDEN;                  // Rivalry of Warlords
        boolean nsLock = hasOwnRule(m, EffectParts.RestrictionKind.NO_NORMAL_SUMMON_THE_TURN_SUMMONED);
        if (nsLock && state.player(player).normalSummonUsed()) return E_ALREADY_SUMMONED;
        boolean aCounters = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_REMOVES_2_A_COUNTERS);
        boolean ice = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_REMOVES_4_ICE_COUNTERS);             // Snowdust Dragon
        boolean bothSides = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_TRIBUTES_EITHER_FIELD);      // Reptilianne Vaskii
        List<CardInstance> mats = new ArrayList<>();
        for (int uid : materialUids) {
            CardInstance c = state.card(uid);
            if (c == null || c.zone() != ZoneType.MONSTER_ZONE || c.controller() != side && !aCounters && !bothSides && !ice) return E_MATERIALS;
            mats.add(c);
        }
        if (!proc.materials().test(new Ctx(m, player, List.of()), mats)) return E_MATERIALS;
        if (sends && mats.stream().anyMatch(c -> !new Ctx(m, player, List.of()).canReachGraveyard(c))) return E_MATERIALS;
        if (!mats.isEmpty() && !proc.selectsMaterials() && !sends && !hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_RETURNS_TO_HAND) && ruleActive(EffectParts.RestrictionKind.NO_TRIBUTES)) return E_TRIBUTES;
        if (proc.selectsMaterials() && state.player(player).freeMonsterZone() < 0) return E_NO_ZONE;
        CardInstance counters = null;                                                // Endymion
        if (hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_REMOVES_SIX_SPELL_COUNTERS)) {
            counters = sixCounterHolder(player, m);
            if (counters == null) return E_MATERIALS;
        }
        if (m.zone() == ZoneType.HAND && !payHandTax(player, m, true)) return E_HAND_TAX;   // Chain Energy
        if (counters != null) addSpellCounters(counters, -6);
        boolean back = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_RETURNS_TO_HAND);             // Mist Condor
        int materialAtk = mats.stream().filter(c -> c.data.isMonster()).mapToInt(c -> Math.max(0, c.data.monster().atk())).sum();   // Garzett : Jetons compris
        if (!proc.selectsMaterials()) for (CardInstance c : mats) {
            boolean theirs = c.controller() != player;
            moveCard(c, back ? ZoneType.HAND : ZoneType.GRAVEYARD, -1);
            if (theirs) removedBy.put(c.uid, new int[]{c.incarnation(), player});       // Coppelia : retiré par l'adversaire (Lava Golem)
            if (!sends && !back && state.card(c.uid) != null) tributedFor.put(c.uid, new int[]{c.incarnation(), m.uid});   // Turret Warrior
        }
        if (hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_SHUFFLES_GRAVEYARD_MONSTERS)) {                 // Exodius
            Ctx paying = new Ctx(m, player, List.of()).paying();
            state.player(player).graveyard().stream().filter(c -> c.data.isMonster()).toList().forEach(paying::sendToDeckBottom);
            paying.shuffleDeck(player);
        }
        // Lava Golem placé chez l'adversaire : Kaiser Colosseum ne limite que l'adversaire de son contrôleur (EDOPro)
        int zone = side == player ? state.player(side).freeMonsterZone() : state.player(side).freeMonsterZoneUncapped();
        if (zone < 0) return E_NO_ZONE;
        if (proc.lpCost() > 0) new Ctx(m, player, List.of()).paying().payLifePoints(proc.lpCost());   // Andro Sphinx
        if (hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_ONCE_PER_TURN)) new Ctx(m, player, List.of()).markUsedOncePerDuel("procedure:" + m.data.id() + ":" + state.turnNumber());
        if (aCounters) {                                                  // 1 de chaque monstre choisi, ou 2 du seul choisi
            Ctx paying = new Ctx(m, player, List.of()).paying();
            for (CardInstance c : mats)
                paying.setCardCounter(c, EffectContext.A_COUNTER, paying.cardCounter(c, EffectContext.A_COUNTER) - (mats.size() == 1 ? 2 : 1));
        }
        if (ice) removeIceCounters(m, player, mats, 4);
        placeProcedureMonster(m, zone, side, SummonType.SPECIAL);
        cardCounters.put(m.uid + ":" + EffectContext.PROCEDURE_ATK_COUNTER, new int[]{m.incarnation(), materialAtk});
        if (back) cardCounters.put(m.uid + ":returned", new int[]{m.incarnation(), 1});
        if (nsLock) state.player(player).setNormalSummonUsed(true);          // Lava Golem : plus d'Invocation Normale ce tour
        if (proc.selectsMaterials() && !mats.isEmpty())                       // Gradius' Option : lien vers le monstre choisi
            procedureLinks.put(m.uid, new int[]{mats.getFirst().uid, mats.getFirst().incarnation()});
        procedureSummons.put(m.uid, m.incarnation());
        if (fromDeck) state.shuffleDeck(player, rng);
        askProcedurePosition(player, m);
        return null;
    }

    /** Retire {@code n} Compteurs Glace des monstres choisis : 1 de chacun, puis le reste dans l'ordre du choix. */
    private void removeIceCounters(CardInstance source, int player, List<CardInstance> from, int n) {
        Ctx paying = new Ctx(source, player, List.of()).paying();
        int left = n;
        for (int pass = 0; pass < 2; pass++)
            for (CardInstance c : from) {
                int have = paying.cardCounter(c, EffectContext.ICE_COUNTER), take = Math.min(left, pass == 0 ? Math.min(1, have) : have);
                paying.setCardCounter(c, EffectContext.ICE_COUNTER, have - take);
                left -= take;
            }
    }

    private static final String SPELL_COUNTER = "shown_spell";                  // MfcScripts.SPELL_COUNTER

    private CardInstance sixCounterHolder(int player, CardInstance summoned) {
        for (EffectDefinition e : effectsOf(summoned))
            if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.PROCEDURE_REMOVES_SIX_SPELL_COUNTERS)
                for (CardInstance c : state.allCards())
                    if (c.zone().isOnField() && c.isFaceUp() && c.controller() == player && spellCountersOn(c) >= 6
                            && e.restriction().affected().test(new Ctx(summoned, player, List.of()), c)) return c;
        return null;
    }

    private int spellCountersOn(CardInstance c) { return new Ctx(c, c.controller(), List.of()).cardCounter(c, SPELL_COUNTER); }

    private void addSpellCounters(CardInstance c, int n) {
        new Ctx(c, c.controller(), List.of()).setCardCounter(c, SPELL_COUNTER, spellCountersOn(c) + n);
    }

    /**
     * Destructions remplacées par le retrait de Compteurs Magie : renvoie les cartes sauvées (compteurs retirés).
     * shortcut: appliqué tout seul (« you can ») et carte par carte au combat ; demander au joueur quand un cas l'exigera.
     */
    /** Cartes du Cimetière qu'on peut bannir pour que {@code victim} (et les autres cartes concernées) ne soit pas détruite. */
    private List<CardInstance> graveGuards(CardInstance victim) {
        if (!victim.zone().isOnField() || !victim.isFaceUp() || noBanishing()
                || !anyDeclares(EffectParts.RestrictionKind.BANISH_FROM_GRAVE_TO_GUARD)
                && !anyDeclares(EffectParts.RestrictionKind.BANISH_FROM_GRAVE_TO_GUARD_VS_OPPONENT)) return List.of();
        return state.player(victim.controller()).graveyard().stream().filter(g -> guardsFromGrave(g, victim)).toList();
    }

    private boolean guardsFromGrave(CardInstance guard, CardInstance victim) {
        for (EffectDefinition e : effectsOf(guard))
            if (e.restriction() != null && (e.restriction().kind() == EffectParts.RestrictionKind.BANISH_FROM_GRAVE_TO_GUARD
                    || e.restriction().kind() == EffectParts.RestrictionKind.BANISH_FROM_GRAVE_TO_GUARD_VS_OPPONENT
                            && guardAgainst != victim.controller())
                    && e.restriction().affected().test(new Ctx(guard, victim.controller(), List.of()), victim)) return true;
        return false;
    }

    private int guardAgainst = -1;   // joueur dont l'effet détruit (−1 : combat)
    private final Map<Integer, Integer> guardChoice = new HashMap<>();   // joueur → gardien choisi pour le combat en cours
    private final int[] graveGuardAsked = {-1, -1};
    private int pendingGuard = -1;

    private List<CardInstance> savedBySpellCounters(List<CardInstance> doomed) {
        List<CardInstance> saved = new ArrayList<>();
        for (CardInstance c : doomed)
            if (c.zone().isOnField() && c.isFaceUp() && !effectsNegated(c) && spellCountersOn(c) > 0
                    && hasOwnRule(c, EffectParts.RestrictionKind.SPELL_COUNTER_INSTEAD_OF_DESTRUCTION)) {
                addSpellCounters(c, -1);
                saved.add(c);
            }
        for (CardInstance guard : state.allCards()) {
            if (!guard.zone().isOnField() || !guard.isFaceUp() || effectsNegated(guard)
                    || !hasOwnRule(guard, EffectParts.RestrictionKind.SPELLCASTERS_SAVED_BY_SPELL_COUNTERS)) continue;
            Ctx ctx = new Ctx(guard, guard.controller(), List.of());
            if (ctx.cardCounter(guard, "saver_turn") == state.turnNumber()) continue;
            List<CardInstance> casters = doomed.stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE && !saved.contains(c)
                    && ctx.race(c) == com.ygocraft.engine.card.MonsterRace.SPELLCASTER).toList();
            List<CardInstance> holders = new ArrayList<>(state.allCards().stream().filter(c -> c.zone().isOnField() && c.isFaceUp()
                    && c.controller() == guard.controller() && spellCountersOn(c) > 0).toList());
            if (casters.isEmpty() || holders.stream().mapToInt(this::spellCountersOn).sum() < casters.size()) continue;
            holders.sort(java.util.Comparator.comparing((CardInstance c) -> c != guard));     // les siens d'abord
            int left = casters.size();
            for (CardInstance h : holders) {
                int take = Math.min(left, spellCountersOn(h));
                if (take > 0) addSpellCounters(h, -take);
                left -= take;
            }
            ctx.setCardCounter(guard, "saver_turn", state.turnNumber());
            saved.addAll(casters);
        }
        return saved;
    }

    /** {Xyz à poser, monstre qu'il remplace, zone} : le Matériel à détacher est en train d'être choisi (Number 21). */
    private Object[] pendingDetach;

    private static final int CHOOSE_FAMILIAR = -2;
    private int pendingDeckProcedure = -1;       // -1 : rien ; CHOOSE_FAMILIAR : quel monstre du Deck ? ; sinon son uid : quels matériels ?

    /** Familiar-Possessed : demande les 2 matériels (0 carte = le joueur renonce ; rien n'est modifié avant). */
    private String askProcedurePair(int player, CardInstance m) {
        List<CardInstance> mats = procedurePairs(player, m);
        if (mats.isEmpty()) return E_MATERIALS;
        pendingDeckProcedure = m.uid;
        boolean one = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_ONLY_FROM_DECK);
        pendingSelect = new PendingDecision.SelectCards(player, one ? "ygocraft.select.tribute" : "ygocraft.select.possess_materials",
                mats.stream().map(c -> c.uid).toList(), mats.stream().map(c -> c.data.id()).toList(), 0, one ? 1 : 2);
        return null;
    }

    /** Familiar-Possessed depuis le Deck : le joueur choisit le monstre, puis les 2 matériels (0 carte = il renonce, rien n'a bougé). */
    private String deckProcedure(int player) {
        if (summonForbidden(true, player) || onlySynchroBan(player)) return E_SUMMON_FORBIDDEN;
        Map<Long, CardInstance> options = new java.util.LinkedHashMap<>();
        for (CardInstance c : state.player(player).deck())
            if ((hasOwnRule(c, EffectParts.RestrictionKind.PROCEDURE_ALSO_FROM_DECK)
                    || hasOwnRule(c, EffectParts.RestrictionKind.PROCEDURE_ONLY_FROM_DECK)) && !prohibited(c) && !warlordsForbid(c, player)
                    && !procedurePairs(player, c).isEmpty()) options.putIfAbsent(c.data.id(), c);
        if (options.isEmpty()) return E_MATERIALS;
        pendingDeckProcedure = CHOOSE_FAMILIAR;
        pendingSelect = new PendingDecision.SelectCards(player, "ygocraft.select.special_summon",
                options.values().stream().map(c -> c.uid).toList(), List.copyOf(options.keySet()), 0, 1);
        return null;
    }

    /** Monstres de {@code player} acceptés, seuls ou en paire, par la procédure de {@code m}. */
    private List<CardInstance> procedurePairs(int player, CardInstance m) {
        EffectParts.SummonProcedure proc = summonProcedureOf(m.data);
        Ctx ctx = new Ctx(m, player, List.of());
        List<CardInstance> mine = state.player(player).monsters();
        return mine.stream().filter(a -> proc.materials().test(ctx, List.of(a))
                || mine.stream().anyMatch(b -> a != b && proc.materials().test(ctx, List.of(a, b)))).toList();
    }

    private final Map<Integer, Integer> procedureSummons = new HashMap<>();       // uid → incarnation (procédure depuis la main)
    private int pendingBanishProcedureUid = -1;

    /** Invocation en bannissant des cartes de son Cimetière : le joueur choisit lesquelles (rien n'est modifié avant). */
    /** Les cartes choisies satisfont la procédure, et aucune n'est de trop (Machina Fortress). */
    private boolean minimalMaterials(CardInstance m, int player, EffectParts.SummonProcedure proc, List<Integer> uids) {
        Ctx ctx = new Ctx(m, player, List.of());
        List<CardInstance> chosen = uids.stream().map(state::card).toList();
        return proc.materials().test(ctx, chosen) && chosen.stream().noneMatch(x ->
                proc.materials().test(ctx, chosen.stream().filter(c -> c != x).toList()));
    }

    /** Règle d'ensemble des cartes payées pour une procédure : mêmes conditions à la réponse et pour les bots (zone comprise). */
    private boolean procedureSelectionAllowed(CardInstance m, int player, EffectParts.SummonProcedure proc, List<Integer> uids) {
        List<CardInstance> chosen = uids.stream().map(state::card).toList();
        return proc.eachMatched(new Ctx(m, player, List.of()), chosen)
                && (!hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_CHECKS_CHOSEN) || minimalMaterials(m, player, proc, uids))
                && (!hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_DISTINCT_NAMES)
                || chosen.stream().map(c -> c.data.name()).distinct().count() == chosen.size())
                && procedureZone(player, (int) chosen.stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == player).count());
    }

    /** Les monstres du Terrain que Void Expansion permet de bannir à la place de ceux du Cimetière (ou avec eux). */
    private List<CardInstance> withOwnFieldPayments(int player, CardInstance m, List<CardInstance> options) {
        var kind = EffectParts.RestrictionKind.PROCEDURE_ALSO_BANISHES_OWN_FIELD;
        if (!anyDeclares(kind)) return options;
        List<CardInstance> out = new ArrayList<>(options);
        for (CardInstance src : state.allCards()) {
            if (src.controller() != player || !src.zone().isOnField() || !src.isFaceUp() || !mayDeclare(src, kind) || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src)) {
                if (e.restriction() == null || e.restriction().kind() != kind) continue;
                Ctx k = new Ctx(src, player, List.of());
                if (!e.restriction().affected().test(k, m)) continue;
                for (CardInstance f : state.player(player).monsters())
                    if (!out.contains(f) && e.restriction().affected().test(k, f)) out.add(f);
            }
        }
        return out;
    }

    /** {@code probe} : vérifie seulement que les cartes à payer existent, sans ouvrir la demande (marqueur de l'écran). */
    private String banishingProcedure(int player, CardInstance m, EffectParts.SummonProcedure proc, boolean probe) {
        Ctx ctx = new Ctx(m, player, List.of());
        boolean fromField = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_BANISHES_FROM_FIELD);          // Vampire Genesis
        boolean all = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_BANISHES_ALL_FIELD_AND_GRAVEYARD);   // Ananta
        boolean fromHand = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_BANISHES_FROM_HAND);
        boolean fromDeck = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_BANISHES_FROM_DECK);             // Malefic
        boolean anywhere = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_BANISHES_HAND_FIELD_GRAVEYARD);   // Barbaros Ür
        boolean fromExtra = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_BANISHES_FROM_EXTRA);           // Malefic Stardust
        boolean detaches = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_DETACHES);                       // Xyz Remora
        boolean either = hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_BANISHES_EITHER_FIELD);            // Sophia
        List<CardInstance> options = detaches ? state.player(player).monsters().stream().flatMap(x -> x.overlayUnits().stream()).toList()
                : !proc.sends() && banishForbidden(player) ? List.of()
                : either ? state.monstersOnField().stream().filter(c -> c.isFaceUp() && proc.banishFilter().test(ctx, c)).toList()
                : anywhere ? java.util.stream.Stream.concat(
                        java.util.stream.Stream.concat(state.player(player).hand().stream(), state.player(player).monsters().stream())
                                .filter(c -> c != m && proc.banishFilter().test(ctx, c)),
                        ctx.banishableGraveyardMonsters(proc.banishFilter()).stream()).distinct().toList()
                : hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_BANISHES_HAND_OR_GRAVEYARD) ? java.util.stream.Stream.concat(     // Infernoid
                        state.player(player).hand().stream().filter(c -> c != m && proc.banishFilter().test(ctx, c)),
                        ctx.banishableGraveyardMonsters(proc.banishFilter()).stream().filter(c -> c != m)).toList()
                : fromExtra ? state.player(player).extraDeck().stream().filter(c -> proc.banishFilter().test(ctx, c)).toList()
                : fromDeck ? java.util.stream.Stream.concat(fromHand ? state.player(player).hand().stream().filter(c -> c != m)
                        : java.util.stream.Stream.empty(), state.player(player).deck().stream()).filter(c -> proc.banishFilter().test(ctx, c)).toList()
                : fromHand ? state.player(player).hand().stream().filter(c -> c != m && proc.banishFilter().test(ctx, c)).toList() : all ? java.util.stream.Stream.concat(state.player(player).monsters().stream().filter(c -> proc.banishFilter().test(ctx, c)),
                        ctx.banishableGraveyardMonsters(proc.banishFilter()).stream()).distinct().toList()
                : fromField ? state.player(player).monsters().stream().filter(c -> proc.banishFilter().test(ctx, c)).toList()
                : hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_BANISHES_ANY_CARD) ? (!ctx.canBanishFromGraveyard() ? List.<CardInstance>of()
                        : state.player(player).graveyard().stream().filter(c -> proc.banishFilter().test(ctx, c)).toList())
                : !proc.sends() ? ctx.banishableGraveyardMonsters(proc.banishFilter()) : state.allCards().stream()
                .filter(c -> !c.isToken() && ctx.canReachGraveyard(c))                  // « by sending … to the GY »
                .filter(c -> (c != m || hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_CHECKS_CHOSEN)) && (c.controller() == player || c.zone().isOnField() && hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_SENDS_OPPONENT_CARDS))
                        && (c.zone().isOnField() || c.zone() == ZoneType.HAND) && proc.banishFilter().test(ctx, c)).toList();
        if (!proc.sends() && !banishForbidden(player)) options = withOwnFieldPayments(player, m, options);     // Void Expansion
        if (options.size() < proc.banishCount()) return E_MATERIALS;
        if (hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_CHECKS_CHOSEN) && !proc.materials().test(ctx, options)) return E_MATERIALS;
        if (hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_DISTINCT_NAMES)
                && options.stream().map(c -> c.data.name()).distinct().count() < proc.banishCount()) return E_MATERIALS;
        // (avec Spirit Elimination, les monstres bannis du Terrain libèrent leur zone)
        int leaving = (int) options.stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == player).count();
        if (!procedureZone(player, all || proc.banishMore() ? leaving : Math.min(leaving, proc.banishCount()))) return E_NO_ZONE;
        if (!canPayHandTax(player, m, true)) return E_HAND_TAX;
        if (!proc.banishEach().isEmpty() && !proc.eachMatched(ctx, options)) return E_MATERIALS;     // un de chaque
        if (probe) return null;
        pendingBanishProcedureUid = m.uid;
        pendingSelect = new PendingDecision.SelectCards(player, detaches ? "ygocraft.select.detach" : proc.sends() ? "ygocraft.select.send_to_graveyard" : fromField || either ? "ygocraft.select.banish_field"
                : options.stream().anyMatch(c -> c.zone() != ZoneType.GRAVEYARD) ? "ygocraft.select.banish_materials" : "ygocraft.select.banish_graveyard", options.stream().map(c -> c.uid).toList(),
                options.stream().map(c -> c.data.id()).toList(), all ? options.size() : proc.banishCount(), proc.banishMore() ? options.size() : proc.banishCount());
        return null;
    }

    /** Reste-t-il une place (zone et limite de Kaiser Colosseum) une fois que {@code leaving} de ses monstres ont payé la procédure ? */
    private boolean procedureZone(int player, int leaving) {
        var ps = state.player(player);
        return ps.roomForMonster(leaving) && (leaving > 0 || ps.freeMonsterZoneUncapped() >= 0);
    }

    /** Non Aggression Area : ce joueur ne peut ni Invoquer Normalement, ni Poser, ni Invoquer Spécialement pendant ce tour. */
    private boolean summonLocked(int player) {
        for (int[] l : summonLocks) if (l[0] == player && l[2] == state.turnNumber()) return true;
        return false;
    }

    private final List<int[]> levelLocks = new ArrayList<>();           // {joueur, tour, Niveau minimum interdit}

    private boolean levelLocked(CardInstance m, int player) {
        for (int[] l : levelLocks) if (l[0] == player && l[1] == state.turnNumber() && effectiveLevel(m) >= l[2]) return true;
        return false;
    }

    /** Statues-Barrières, Vanity's Ruler : ce monstre ne peut pas être Invoqué Spécialement par ce joueur. */
    /** Restriction « ce tour » imposée à {@code player} lui-même, filtrée sur la carte (Horse Prince, Lion Emperor). */
    private boolean summonBanned(CardInstance monster, int player, EffectParts.RestrictionKind kind) {
        for (Object[] f : floatingRestrictions)
            if (f[1] == kind && (int) f[4] == player && (int) f[0] >= state.turnNumber()
                    && ((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], (int) f[4], List.of()), monster)) return true;
        return false;
    }

    private final List<Object[]> lockedExcept = new ArrayList<>();                          // {nom, carte épargnée, incarnation}
    private final Map<Integer, List<String>> declaredNameLinks = new HashMap<>();          // n° de maillon → noms proposés
    /** « You cannot activate cards, or the effects of cards, with that name » (ce tour ou pour le reste du Duel). */
    private boolean nameLocked(int player, CardInstance c) {
        for (Object[] l : lockedExcept)                                   // Mistaken Accusation
            if (l[0].equals(com.ygocraft.engine.effect.Filters.nameOf(c))
                    && !(c == l[1] && c.incarnation() == (int) l[2])) return true;
        if (lockedNames.isEmpty() && duelLockedNames.isEmpty()) return false;
        String key = player + ":" + com.ygocraft.engine.effect.Filters.nameOf(c);
        return lockedNames.contains(key) || duelLockedNames.contains(key);
    }

    private boolean onlySynchroBan(int player) {
        return floatingRestrictions.stream().anyMatch(f -> f[1] == EffectParts.RestrictionKind.NO_SPECIAL_SUMMON_EXCEPT_SYNCHRO_USING
                && (int) f[4] == player && (int) f[0] >= state.turnNumber());
    }

    /** « You can only Special Summon "X" once per turn » : déjà fait ce tour. */
    private boolean sameNameSummonedThisTurn(CardInstance monster, int player) {
        return hasOwnRule(monster, EffectParts.RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME)
                && specialSummons.stream().anyMatch(a -> (int) a[0] == state.turnNumber() && (int) a[1] == player
                && ((CardData) a[2]).name().equals(monster.data.name()));
    }

    /** « You can only Synchro Summon "X" once per turn » (Accel Synchron) : déjà fait ce tour. */
    private boolean synchroNameUsed(CardInstance monster, int player) {
        return hasOwnRule(monster, EffectParts.RestrictionKind.SYNCHRO_SUMMON_ONCE_PER_TURN_BY_NAME)
                && specialSummons.stream().anyMatch(a -> (int) a[0] == state.turnNumber() && (int) a[1] == player
                && a[3] == com.ygocraft.engine.summon.SummonType.SYNCHRO && ((CardData) a[2]).name().equals(monster.data.name()));
    }

    private boolean summonBlocked(CardInstance monster, int player) {
        if (sameNameSummonedThisTurn(monster, player)) return true;
        if (bannedThisTurn(monster)) return true;                                   // Photon Sanctuary
        if (onlySynchroBan(player) && !(monster.zone() == ZoneType.EXTRA_DECK && monster.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO)) return true;
        if (levelLocked(monster, player) || summonBanned(monster, player, EffectParts.RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING)) return true;
        if (restricted(monster, EffectParts.RestrictionKind.SPECIAL_SUMMON_BLOCKED)) return true;
        for (Object[] f : floatingRestrictions)          // verrou « ce tour » posé sur l'adversaire (Nekroz of Sophia)
            if (f[1] == EffectParts.RestrictionKind.OPPONENT_SPECIAL_SUMMON_BLOCKED && (int) f[4] != player && (int) f[0] >= state.turnNumber()
                    && ((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], (int) f[4], List.of()), monster)) return true;
        if (handGraveSpellTrapBan(monster)) return true;
        if (monster.zone() != ZoneType.EXTRA_DECK) for (Object[] f : floatingRestrictions)          // Masked Chameleon
            if (f[1] == EffectParts.RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_NON_EXTRA && (int) f[4] == player
                    && (int) f[0] >= state.turnNumber() && (resolving == null || resolving.source() != f[3])) return true;
        // Message in a Bottle : seulement par Invocation Xyz (sauf son propre effet)
        if (!(monster.zone() == ZoneType.EXTRA_DECK && monster.data.monster().isXyz())) for (Object[] f : floatingRestrictions)
            if (f[1] == EffectParts.RestrictionKind.CONTROLLER_SPECIAL_SUMMONS_ONLY_XYZ && (int) f[4] == player && (int) f[0] >= state.turnNumber()
                    && (resolving == null || resolving.source() != f[3])) return true;
        for (CardInstance src : state.allCards()) {
            if (src == consideredGone || !src.zone().isOnField() || !src.isFaceUp()) continue;
            // l'adversaire (OPPONENT_…) ou, pour une carte sur le Terrain, son propre contrôleur (The First Monarch)
            var kind = src.controller() == player ? EffectParts.RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING
                    : EffectParts.RestrictionKind.OPPONENT_SPECIAL_SUMMON_BLOCKED;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && (e.restriction().kind() == kind || pendulumSummoning && src.controller() == player
                        && e.restriction().kind() == EffectParts.RestrictionKind.CONTROLLER_CANNOT_PENDULUM_SUMMON_MATCHING)
                        && (e.key().endsWith("_unnegatable") || !effectsNegated(src))          // « This effect cannot be negated »
                        && e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), monster)) return true;
        }
        return false;
    }

    /** El Shaddoll Anoyatyllis : ni depuis la main ni depuis le Cimetière par un effet de Magie / Piège. */
    private boolean handGraveSpellTrapBan(CardInstance monster) {
        if (monster.zone() != ZoneType.HAND && monster.zone() != ZoneType.GRAVEYARD) return false;
        CardInstance by = resolving != null ? resolving.source() : summonQuery;
        return by != null && (by.data.isSpell() || by.data.isTrap() || by.zone() == ZoneType.SPELL_TRAP_ZONE) && !by.isTrapMonster()
                && ruleActive(EffectParts.RestrictionKind.NO_HAND_GRAVE_SUMMON_BY_SPELL_TRAP);
    }

    private final int[] nonXyzSummonTurn = {-1, -1};                    // Message in a Bottle
    private final int[] nonPendulumTurn = {-1, -1};                     // Pot of Riches : Invocation Spéciale non Pendule
    private final int[] specialSummonTurn = {-1, -1};                   // Scary Moth : dernier tour d'Invocation Spéciale
    private final List<Object[]> specialSummonData = new ArrayList<>();   // {tour, joueur, carte} : survit au départ du monstre
    private final List<int[]> specialSummonOrigins = new ArrayList<>();  // {tour, joueur, uid, hors Extra Deck, Type}

    /** Scary Moth : déjà Invoqué Spécialement ce tour (y compris dans un maillon précédent de la chaîne en cours). */
    private boolean specialSummonedAlready(int player) {
        if (!ruleActive(EffectParts.RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN)) return false;
        if (specialSummonTurn[player] == state.turnNumber()) return true;
        boolean earlier = false;
        for (int i = events.size() - 1; i >= Math.max(0, triggerScan); i--) {
            if (events.get(i) instanceof DuelEvent.ChainLinkResolved) earlier = true;
            else if (earlier && events.get(i) instanceof DuelEvent.Summoned s && s.player() == player && s.type().isSpecial()) return true;
        }
        return false;
    }

    /** « You cannot Special Summon … » ce tour-ci : sauf par la carte elle-même (Pot of Duality) ou par une carte du même nom. */
    private boolean pendulumExempt;                        // Pot of Riches : l'Invocation Pendule reste permise

    private boolean floatingSpecialSummonBan(int player) {
        return floatingRestrictions.stream().anyMatch(f -> (int) f[4] == player && (int) f[0] >= state.turnNumber()
                && (f[1] == EffectParts.RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_EXCEPT_PENDULUM && !pendulumExempt
                || f[1] == EffectParts.RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON
                        && (resolving == null || resolving.source() != f[3])
                || f[1] == EffectParts.RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_EXCEPT_SAME_NAME
                        && (resolving == null || !resolving.source().data.name().equals(((CardInstance) f[3]).data.name()))));
    }

    private CardInstance summonQuery;                         // carte dont l'effet demande « puis-je Invoquer ? » (hors résolution)

    private boolean sameNameAsEffect(CardInstance src) {
        CardInstance by = resolving != null ? resolving.source() : summonQuery;
        return by != null && by.data.name().equals(src.data.name());
    }

    private boolean summonForbidden(boolean special, int player) {
        if (special && summonLocked(player)) return true;
        if (summonLimitReached(player)) return true;
        if (special && specialSummonedAlready(player)) return true;
        if (opponentForbids(player, EffectParts.RestrictionKind.OPPONENT_CANNOT_SUMMON_OR_SET_MONSTERS)) return true;
        if (special && opponentForbids(player, EffectParts.RestrictionKind.OPPONENT_CANNOT_SPECIAL_SUMMON)) return true;   // Guard Dog
        if (special && floatingSpecialSummonBan(player)) return true;
        for (Object[] f : floatingRestrictions)          // « You cannot Summon other monsters this turn » (Stray Lambs) : Poser reste permis
            if (f[1] == EffectParts.RestrictionKind.CONTROLLER_CANNOT_SUMMON && (int) f[4] == player && (int) f[0] >= state.turnNumber()
                    && (resolving == null || resolving.source() != f[3])) return true;     // « other monsters » : pas l'effet de la carte elle-même (Gateway)
        for (CardInstance src : state.allCards())
            if (src != consideredGone && src.controller() == player && src.zone().isOnField() && src.isFaceUp()
                    && (hasOwnRule(src, EffectParts.RestrictionKind.CONTROLLER_CANNOT_SUMMON)
                    || special && hasOwnRule(src, EffectParts.RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON)   // Acid Golem
                    || special && hasOwnRule(src, EffectParts.RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_EXCEPT_SAME_NAME)   // Ra's Disciple
                        && !sameNameAsEffect(src))
                    && !effectsNegated(src)) return true;
        if (special) for (CardInstance m : state.monstersOnField()) {             // Djinn Releaser of Rituals
            int[] lock = cardCounters.get(m.uid + ":djinn_lock");
            if (lock != null && lock[0] == m.incarnation() && m.isFaceUp() && lock[1] - 1 != player) return true;
        }
        return summonsStopped(special);
    }

    /** Un effet « ce tour-ci » de l'adversaire de {@code player} lui interdit quelque chose (Guard Dog, Searchlightman). */
    private boolean opponentForbids(int player, EffectParts.RestrictionKind kind) {
        for (Object[] f : floatingRestrictions)
            if (f[1] == kind && (int) f[4] != player && (int) f[0] >= state.turnNumber()) return true;
        return false;
    }

    /** Ce joueur ne peut ni Poser de carte ni mettre un monstre face verso (Searchlightman). */
    private boolean cannotSet(int player) {
        if (opponentForbids(player, EffectParts.RestrictionKind.OPPONENT_CANNOT_SET)) return true;
        for (Object[] f : floatingRestrictions)
            if (f[1] == EffectParts.RestrictionKind.CONTROLLER_CANNOT_SET && (int) f[4] == player && (int) f[0] >= state.turnNumber()) return true;
        return controllerRule(DuelState.opponentOf(player), EffectParts.RestrictionKind.OPPONENT_CANNOT_SET)   // Dark Simorgh
                || controllerRule(player, EffectParts.RestrictionKind.CONTROLLER_CANNOT_SET);        // Rocket Arrow Express
    }

    private boolean cannotSetSpellTraps(int player) {
        for (Object[] f : floatingRestrictions)   // Cold Feet
            if (f[1] == EffectParts.RestrictionKind.CONTROLLER_CANNOT_SET_SPELL_TRAPS && (int) f[4] == player && (int) f[0] >= state.turnNumber()) return true;
        return cannotSet(player) || opponentForbids(player, EffectParts.RestrictionKind.OPPONENT_CANNOT_SET_SPELL_TRAPS) || nobodyMaySetSpellTraps();
    }

    private boolean nobodyMaySetSpellTraps() {
        if (!anyDeclares(EffectParts.RestrictionKind.NOBODY_CAN_SET_SPELL_TRAPS)) return false;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || !hasOwnRule(src, EffectParts.RestrictionKind.NOBODY_CAN_SET_SPELL_TRAPS)
                    || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.NOBODY_CAN_SET_SPELL_TRAPS
                        && e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), src)) return true;
        }
        return false;
    }

    /** « Les effets de monstre ne peuvent pas être activés » : vaut aussi pour les déclencheurs et les FLIP. */
    /** Spell Wall : Invocation d'un Magicien qui ne peut pas être annulée. */
    private boolean summonCannotBeNegated(CardInstance m) { return guardedSummon(m) || restricted(m, EffectParts.RestrictionKind.SUMMONS_CANNOT_BE_NEGATED); }

    /** Invoqués Spécialement (uid → incarnation) : tout autre monstre du Terrain a été Invoqué Normalement ou Posé. */
    private final Map<Integer, Integer> specialIncarnations = new HashMap<>();

    /** Noble Knight Eachtar : Invocations protégées par un Matériel (uid → incarnation). */
    private final Map<Integer, Integer> guardedSummons = new HashMap<>();

    private boolean guardedSummon(CardInstance m) { return Integer.valueOf(m.incarnation()).equals(guardedSummons.get(m.uid)); }

    /** Matériels (relevés AVANT qu'ils partent) qui protègent l'Invocation de {@code summoned}. */
    private boolean materialProtects(List<CardInstance> mats, CardInstance summoned) {
        for (CardInstance c : mats) {
            if (effectsNegated(c) || !hasOwnRule(c, EffectParts.RestrictionKind.MATERIAL_PROTECTS_SUMMON)) continue;
            for (EffectDefinition e : effectsOf(c))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.MATERIAL_PROTECTS_SUMMON
                        && e.restriction().affected().test(new Ctx(c, c.controller(), List.of()), summoned)) return true;
        }
        return false;
    }

    /** Spell Wall : {@code player} ne peut rien activer à la suite de l'Invocation dont la fenêtre est ouverte. */
    private boolean silencedByWall(int player) {
        if (responseWindow == null || !responseWindow.startsWith("summon:")) return false;
        CardInstance m = state.card(Integer.parseInt(responseWindow.substring(7)));
        return m != null && wallAgainst(m, player);
    }

    private boolean wallAgainst(CardInstance summoned, int player) {
        if (guardedSummon(summoned) && summoned.controller() != player) return true;      // Noble Knight Eachtar
        for (Object[] f : floatingRestrictions)
            if ((int) f[0] >= state.turnNumber() && f[1] == EffectParts.RestrictionKind.OPPONENT_CANNOT_ANSWER_SUMMON && (int) f[4] != player
                    && ((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], (int) f[4], List.of()), summoned)) return true;
        return false;
    }

    /** Compteur de Designer Frightfur : ce monstre compte comme « Frightfur » pour une Invocation Fusion. */
    public static final String TREATED_AS_FRIGHTFUR = "treated_frightfur";

    private boolean monsterEffectsBlocked(CardInstance c) {
        Integer silenced = silencedMonsters.get(c.uid);                 // Cyber Network
        if (silenced != null && silenced == c.incarnation() && c.zone() == ZoneType.MONSTER_ZONE) return true;
        return (c.data.isMonster() || c.isTrapMonster()) && restricted(c, EffectParts.RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED);
    }

    /** Une carte face recto (non annulée) contrôlée par {@code player} porte cette règle. */
    private boolean banishedByReturner(CardInstance c) {   // Nopenguin
        if (!anyDeclares(EffectParts.RestrictionKind.BANISHED_INSTEAD_OF_HAND_BY)) return false;
        for (CardInstance src : state.allCards())
            if (src.zone().isOnField() && src.isFaceUp() && mayDeclare(src, EffectParts.RestrictionKind.BANISHED_INSTEAD_OF_HAND_BY)
                    && !effectsNegated(src) && ownRuleAllows(src, EffectParts.RestrictionKind.BANISHED_INSTEAD_OF_HAND_BY, resolving.source())) return true;
        return false;
    }

    /** Interdiction portée par une carte sur le Terrain, ou posée « ce tour » (Stilts Launcher, Nekroz of Sophia). */
    private boolean cannotNormalSummonOrSet(int player) {
        EffectParts.RestrictionKind kind = EffectParts.RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_OR_SET;
        return controllerRule(player, kind)
                || floatingRestrictions.stream().anyMatch(f -> f[1] == kind && (int) f[4] == player && (int) f[0] >= state.turnNumber());
    }

    private boolean controllerRule(int player, EffectParts.RestrictionKind kind) {
        for (CardInstance src : state.allCards())
            if (src.controller() == player && src.zone().isOnField() && src.isFaceUp() && hasOwnRule(src, kind) && !effectsNegated(src)) return true;
        return false;
    }

    /** Une carte de l'adversaire interdit ceci à {@code player} (son filtre, testé sur elle-même, dit quand la règle vaut). */
    private boolean monsterSetForbidden(int player) {
        return opponentSourceRule(player, EffectParts.RestrictionKind.OPPONENT_CANNOT_SET_MONSTERS);   // Yang Zing Prana
    }

    private boolean opponentSourceRule(int player, EffectParts.RestrictionKind kind) {
        if (!anyDeclares(kind)) return false;
        for (CardInstance src : state.allCards()) {
            if (src.controller() == player || !src.zone().isOnField() || !src.isFaceUp()
                    || !hasOwnRule(src, kind) || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == kind
                        && e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), src)) return true;
        }
        return false;
    }

    private boolean tributeSummonForbidden(CardInstance monster, int player) {
        for (CardInstance src : state.allCards()) {
            if (src.controller() != player || !src.zone().isOnField() || !src.isFaceUp() || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.CONTROLLER_CANNOT_TRIBUTE_SUMMON
                        && e.restriction().affected().test(new Ctx(src, player, List.of()), monster)) return true;
        }
        return false;
    }

    /** Summon Limit : ce joueur a déjà Invoqué 2 fois ce tour. */
    private boolean summonLimitReached(int player) {
        return ruleActive(EffectParts.RestrictionKind.SUMMON_LIMIT_TWO) && summonsThisTurn[player][0] == state.turnNumber()
                && summonsThisTurn[player][1] >= 2;
    }

    private boolean summonsStopped(boolean special) {
        return ruleActive(EffectParts.RestrictionKind.NO_SUMMONS)
                || floatingRestrictions.stream().anyMatch(f -> (state.phase() != Phase.END || (int) f[0] > state.turnNumber()) && f[1] == EffectParts.RestrictionKind.NO_SUMMONS
                        && (int) f[0] >= state.turnNumber())                                    // Calming Magic
                || (special && ruleActive(EffectParts.RestrictionKind.NO_SPECIAL_SUMMONS));
    }

    private int attributeMask(int uid) {
        CardInstance c = state.card(uid);
        int mask = 0;
        if (c != null) for (com.ygocraft.engine.card.Attribute a : com.ygocraft.engine.card.Attribute.values())
            if (new Ctx(c, c.controller(), List.of()).hasAttribute(c, a)) mask |= 1 << a.ordinal();
        return mask;
    }

    private int summonedRace(int uid) {
        CardInstance c = state.card(uid);
        MonsterRace race = c == null || !c.data.isMonster() ? null : raceOf(c);
        return race == null ? -1 : race.ordinal();                          // Jeton disparu, carte de Magical Hats : sans Type
    }

    /** « Cannot be Normal Summoned/Set » (une procédure d'Invocation depuis la main qui n'est pas « en plus »). */
    private boolean cannotNormalSummon(CardData data) {
        EffectParts.SummonProcedure p = summonProcedureOf(data);
        return p != null && !p.alsoNormalSummonable() || data.text().startsWith("Cannot be Normal Summoned/Set");   // sans procédure aussi
    }

    /** Fusion à procédure de contact qui n'utilise pas « Polymerization » (sauf « Must be either Fusion Summoned, or … »). */
    private boolean noPolymerization(CardInstance fusion) {
        return summonProcedureOf(fusion.data) != null && !hasOwnRule(fusion, EffectParts.RestrictionKind.FUSION_OR_PROCEDURE_ONLY);
    }

    private EffectParts.SummonProcedure summonProcedureOf(CardData data) {
        for (EffectDefinition e : scripts.effectsOf(data.id())) if (e.summonProcedure() != null) return e.summonProcedure();
        return null;
    }
    private void placeProcedureMonster(CardInstance m, int zone, int player, SummonType type) {
        moveCard(m, ZoneType.MONSTER_ZONE, zone, player);
        m.setPosition(BattlePosition.FACE_UP_ATTACK);
        m.setTurnPlaced(state.turnNumber());
        m.markSummonedThisTurn();
        m.markProperlySummoned();
        noteSummonKind(m, type);
        events.add(new DuelEvent.Summoned(m.uid, player, type));
    }

    /**
     * Invocation Pendule : 2 Échelles en place, une fois par tour. Depuis la main : n'importe quel monstre dont le
     * Niveau est strictement entre les Échelles (zones principales) ; depuis l'Extra Deck : monstres Pendule face recto
     * (n'importe quelle zone Monstre libre). Tous arrivent en même temps, en position d'attaque.
     */
    /** Niveau actuel strictement entre les deux Échelles (un Xyz ou un Lien n'a pas de Niveau). */
    private boolean pendulumLevel(CardInstance c, int s1, int s2) {
        boolean asSeven = c.zone() == ZoneType.EXTRA_DECK && hasOwnRule(c, EffectParts.RestrictionKind.PENDULUM_SUMMONS_AS_LEVEL_7);   // Odd-Eyes Rebellion
        if (!asSeven && (c.data.monster().isLink() || c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.XYZ)) return false;
        int level = asSeven ? 7 : effectiveLevel(c);
        return level > Math.min(s1, s2) && level < Math.max(s1, s2);
    }

    /** Harmonic Oscillation : {tour, uid A, incarnation A, uid B, incarnation B} des Échelles adverses empruntées. */
    private final int[][] borrowedScales = new int[2][];

    /** Jeux d'Échelles utilisables : les siennes, et les empruntées ({échelle, échelle, 1 = Extra Deck seulement}). */
    private List<int[]> scaleSets(int player) {
        List<int[]> sets = new ArrayList<>();
        List<CardInstance> own = state.player(player).pendulumScales();
        if (own.size() == 2) sets.add(new int[]{scaleOf(own.get(0)), scaleOf(own.get(1)), 0});
        int[] b = borrowedScales[player];
        if (b != null && b[0] == state.turnNumber()) {
            CardInstance x = state.card(b[1]), y = state.card(b[3]);
            if (inPendulumZone(x) && x.incarnation() == b[2] && inPendulumZone(y) && y.incarnation() == b[4])
                sets.add(new int[]{scaleOf(x), scaleOf(y), 1});
        }
        return sets;
    }

    private boolean fitsScales(CardInstance c, int[] set) {
        return (set[2] == 0 || c.zone() == ZoneType.EXTRA_DECK) && pendulumLevel(c, set[0], set[1]);
    }

    /** Ces monstres peuvent-ils être Invoqués ensemble par Pendule (un même jeu d'Échelles) ? */
    public boolean sameScales(int player, List<Integer> uids) {
        return scaleSets(player).stream().anyMatch(set -> uids.stream().allMatch(u -> fitsScales(state.card(u), set)));
    }

    private boolean pendulumSummoning;

    private boolean canBePendulumSummoned(CardInstance c, int player) {
        pendulumSummoning = true;
        try { return new Ctx(c, player, List.of()).canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK); }
        finally { pendulumSummoning = false; }
    }

    /** Monstres que {@code player} peut Invoquer par Pendule maintenant (main et Extra Deck face recto) ; vide sinon. */
    public List<Integer> pendulumCandidates(int player) {
        pendulumExempt = true;
        try { return pendulumCandidatesNow(player); } finally { pendulumExempt = false; }
    }

    private List<Integer> pendulumCandidatesNow(int player) {
        PlayerState ps = state.player(player);
        List<int[]> sets = scaleSets(player);
        if (sets.isEmpty() || ps.pendulumSummonUsed() || summonForbidden(true, player)) return List.of();
        List<Integer> out = new ArrayList<>();
        for (CardInstance c : state.allCards())
            if (c.controller() == player && c.data.isMonster() && (c.zone() == ZoneType.HAND
                    || c.zone() == ZoneType.EXTRA_DECK && c.isFaceUp() && c.data.monster().isPendulum())
                    && sets.stream().anyMatch(set -> fitsScales(c, set)) && canBePendulumSummoned(c, player))
                out.add(c.uid);
        return out;
    }

    /** Échelle actuelle d'une carte (imprimée, ou modifiée par son Effet Pendule). */
    public int pendulumScale(int uid) { return scaleOf(state.card(uid)); }

    private String pendulumSummon(int player, List<Integer> uids, List<Integer> zones) {
        pendulumExempt = true;
        try { return pendulumSummonNow(player, uids, zones); } finally { pendulumExempt = false; }
    }

    private String pendulumSummonNow(int player, List<Integer> uids, List<Integer> zones) {
        String err = requireOpenMainPhase(player);
        if (err != null) return err;
        PlayerState ps = state.player(player);
        if (summonForbidden(true, player)) return E_SUMMON_FORBIDDEN;
        if (ps.pendulumSummonUsed()) return E_ALREADY_SUMMONED;
        List<int[]> sets = scaleSets(player);
        if (sets.isEmpty()) return E_PENDULUM_SCALES;
        if (uids.isEmpty() || new HashSet<>(uids).size() != uids.size()) return E_MATERIALS;
        List<CardInstance> fromHand = new ArrayList<>(), fromExtra = new ArrayList<>();
        for (int uid : uids) {
            CardInstance c = state.card(uid);
            if (c == null || c.controller() != player || !c.data.isMonster()) return E_INVALID_CARD;
            if (sets.stream().noneMatch(set -> fitsScales(c, set))) return E_PENDULUM_SCALES;
            if (!canBePendulumSummoned(c, player)) return E_SUMMON_FORBIDDEN;
            if (hasOwnRule(c, EffectParts.RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME) && uids.stream().filter(u -> u != uid)
                    .map(state::card).anyMatch(o -> o != null && o.data.name().equals(c.data.name()))) return E_SUMMON_FORBIDDEN;
            if (c.zone() == ZoneType.HAND) fromHand.add(c);
            else if (c.zone() == ZoneType.EXTRA_DECK && c.isFaceUp() && c.data.monster().isPendulum()) fromExtra.add(c);
            else return E_INVALID_CARD;
        }
        if (!sameScales(player, uids)) return E_PENDULUM_SCALES;
        // cases : choisies par le joueur, sinon attribuées (main → zones principales libres ; Extra Deck → zones autorisées)
        if (!zones.isEmpty() && zones.size() != uids.size()) return E_NO_ZONE;
        List<Integer> mainFree = new ArrayList<>();
        for (int i = 0; i < PlayerState.MONSTER_ZONES; i++) if (ps.monsterZoneUsable(i)) mainFree.add(i);
        if (!ps.roomForMonster(1 - fromHand.size() - fromExtra.size())) return E_NO_ZONE;   // Kaiser Colosseum
        Map<CardInstance, Integer> placement = new java.util.LinkedHashMap<>();
        List<CardInstance> order = new ArrayList<>(fromHand);
        order.addAll(fromExtra);
        Set<Integer> taken = new HashSet<>();
        boolean emzUsed = ps.usesExtraMonsterZone();
        for (CardInstance c : order) {
            List<Integer> allowed = c.zone() == ZoneType.HAND ? mainFree
                    : com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, player, c.data, true);
            Integer wanted = zones.isEmpty() ? null : zones.get(uids.indexOf(c.uid));
            Integer z = null;
            for (int cand : allowed) {
                if (wanted != null && cand != wanted || taken.contains(cand) || (cand >= PlayerState.EMZ_LEFT && emzUsed)) continue;
                z = cand;
                break;
            }
            if (z == null) return E_NO_ZONE;
            if (z >= PlayerState.EMZ_LEFT) emzUsed = true;
            taken.add(z);
            placement.put(c, z);
        }
        ps.setPendulumSummonUsed(true);
        for (Map.Entry<CardInstance, Integer> en : placement.entrySet())
            placeProcedureMonster(en.getKey(), en.getValue(), player, SummonType.PENDULUM);
        fromHand.forEach(c -> pendulumFromHand.put(c.uid, c.incarnation()));
        // Attaque ou Défense face recto, au choix pour chacun : une question (cocher ceux mis en Défense), puis la fenêtre
        pendulumArrivals = placement.keySet().stream().map(c -> c.uid).toList();
        procedureSummonEvents = events.stream().filter(ev -> ev instanceof DuelEvent.Summoned).toList();
        pendingSelect = new PendingDecision.SelectCards(player, "ygocraft.select.pendulum_defense", pendulumArrivals,
                placement.keySet().stream().map(c -> c.data.id()).toList(), 0, placement.size());
        return null;
    }

    private List<Integer> pendulumArrivals = List.of();
    private final Map<Integer, Integer> pendulumFromHand = new HashMap<>();

    private int scaleZone = -1;

    private int freePendulumZone(int player) {
        PlayerState ps = state.player(player);
        return ps.spellTrapZone(PlayerState.PENDULUM_LEFT) == null ? PlayerState.PENDULUM_LEFT
                : ps.spellTrapZone(PlayerState.PENDULUM_RIGHT) == null ? PlayerState.PENDULUM_RIGHT : -1;
    }

    /** Échelle Pendule : activation d'une carte Magie depuis la main, dans la zone Pendule choisie (chaînable). */
    private String activatePendulumScale(int player, int handUid, int zone) {
        String err = requireOpenMainPhase(player);
        if (err != null) return err;
        CardInstance c = state.card(handUid);
        if (c == null || c.zone() != ZoneType.HAND || c.controller() != player || !isPendulumCard(c)) return E_INVALID_CARD;
        if (zone != PlayerState.PENDULUM_LEFT && zone != PlayerState.PENDULUM_RIGHT) return E_NO_ZONE;
        if (state.player(player).spellTrapZone(zone) != null) return E_NO_ZONE;
        scaleZone = zone;
        return activate(player, new Action.Activate(handUid, SCALE_KEY, List.of()));
    }

    // ---------------------------------------------------------------- activation & chaîne

    private static final int MUTE_ALL = 2;

    /** Aide de test : Compteur d'une carte, lu ({@code value} négatif) ou posé. */
    public int counterForTest(CardInstance c, String key, int value) {
        Ctx ctx = new Ctx(c, c.controller(), List.of());
        if (value >= 0) ctx.setCardCounter(c, key, value);
        return ctx.cardCounter(c, key);
    }

    /** Aide de test : Niveau actuel. */
    public int levelForTest(CardInstance c) { return effectiveLevel(c); }

    private boolean muted(int player) {
        return mutedPlayer == MUTE_ALL || mutedPlayer == player || damageStepMuted == player || mutedByBattler(player) || mutedThisTurn(player);
    }

    private boolean mutedThisTurn(int player) {
        for (Object[] f : floatingRestrictions)
            if (f[1] == EffectParts.RestrictionKind.OPPONENT_CANNOT_ACTIVATE_THIS_TURN && (int) f[4] != player && (int) f[0] >= state.turnNumber()) return true;
        return false;
    }

    /** « If this card battles, your opponent cannot activate cards or effects until the end of the Damage Step » (Frightfur Sheep). */
    private boolean mutedByBattler(int player) {
        EffectParts.RestrictionKind kind = EffectParts.RestrictionKind.MUTES_OPPONENT_WHILE_BATTLING;
        if (pendingAttack == null || !anyDeclares(kind) && floatingRestrictions.stream().noneMatch(f -> f[1] == kind)) return false;
        for (int uid : new int[]{pendingAttack[0], pendingAttack[1]}) {
            CardInstance c = uid == Action.DeclareAttack.DIRECT ? null : state.card(uid);
            if (c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() != player
                    && (restricted(c, kind) || flyingRule(c, kind))) return true;   // Scrap Fist, Dinomic Powerload
        }
        return false;
    }

    /** Restriction « ce tour » (posée par une carte, pas sur la carte elle-même) qui concerne {@code target}. */
    private boolean flyingRule(CardInstance target, EffectParts.RestrictionKind kind) {
        for (Object[] f : floatingRestrictions)
            if ((int) f[0] >= state.turnNumber() && f[1] == kind
                    && ((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], (int) f[4], List.of()), target)) return true;
        return false;
    }

    /** « … until the end of the Damage Step » (Geargiagear Gigant XG) : joueur muet et cartes annulées (uid → incarnation). */
    private int damageStepMuted = -1;
    private final Map<Integer, Integer> damageStepNegated = new HashMap<>();

    private void endDamageStepLocks() { damageStepMuted = -1; damageStepNegated.clear(); }

    private boolean canActivate(int player, CardInstance c, EffectDefinition e) {
        if (!e.type().isActivated() || e.type().isTriggerLike()) return false; // déclencheurs : via pendingTriggers
        if (muted(player)) return false;   // Kogarashi, Star Eater
        // déclencheurs retenus : seule une annulation d'Invocation passe avant eux
        if (!heldTriggers.isEmpty() && state.chain().isEmpty() && e.monsterThreat() != EffectParts.MonsterThreat.NEGATED_MONSTER) return false;
        if ((c.controller() != player && !(e.eitherPlayer() && c.zone().isOnField())) || prohibited(c)) return false;
        if (c.data.isTrap() && jinzoNegates(c)) return false;   // Jinzo
        if (c.data.isTrap() && e.type() == EffectType.CARD_ACTIVATION && trapsLockedByAttacker(player)) return false;   // Torapart
        if (e.type() == EffectType.CARD_ACTIVATION && (spellCard(c, e) || c.data.isTrap()) && spellTrapsLockedByAttacker(player)) return false;
        if (!state.chain().isEmpty() && state.chain().top().effect().key().startsWith("unanswerable")) return false;   // Ra : sans réponse possible
        if (spellCard(c, e) && cardRestrictionActive(EffectParts.RestrictionKind.NO_SPELLS)) return false;    // Spell Canceller
        if (spellCard(c, e) && e.type() == EffectType.CARD_ACTIVATION && !(c.zone().isOnField() && c.turnPlaced() < state.turnNumber()
                && (state.turnPlayer() == c.controller() || c.turnPlaced() < state.turnNumber() - 1))
                && (trapRuleActive(EffectParts.RestrictionKind.SPELLS_MUST_BE_SET)                // Anti-Spell Fragrance
                || monsterSetRule())) return false;   // Warlock of the Ice Barrier
        if ((e.type() == EffectType.CARD_ACTIVATION || c.data.isSpell() || c.data.isTrap())
                && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_ACTIVATED)) return false;   // Fairy of the Spring, Sasuke Samurai #2
        if (e.type() == EffectType.CARD_ACTIVATION && restricted(c, EffectParts.RestrictionKind.CARD_CANNOT_BE_ACTIVATED)) return false;  // Eagle Eye
        // Anti-Magic Arrows : Magies et Pièges (échelles Pendule, effets sur le Terrain et au Cimetière, Pièges-Monstres compris)
        if ((spellCard(c, e) || c.data.isTrap() || c.isTrapMonster() || c.zone() == ZoneType.SPELL_TRAP_ZONE)
                && restricted(c, EffectParts.RestrictionKind.NO_SPELL_TRAP_ACTIVATIONS)) return false;
        if (e.type() == EffectType.CARD_ACTIVATION && c.data.isSpell() && uniqueCopyControlled(c, c.controller())) return false;   // Xyz Change Tactics
        // activer un Monstre Pendule comme Magie n'est pas un effet de monstre (Aromage Rosemary)
        if (!(e.type() == EffectType.CARD_ACTIVATION && c.data.isMonster()) && monsterEffectsBlocked(c)) return false;   // Level Modulation
        if (!state.chain().isEmpty() && state.chain().top().effect().type() == EffectType.CARD_ACTIVATION
                && hasOwnRule(state.chain().top().source(), EffectParts.RestrictionKind.NO_RESPONSE_TO_ITS_ACTIVATION)) return false;   // Xing Zhen Hu
        if (e.type() == EffectType.CARD_ACTIVATION && (spellCard(c, e) || c.data.isTrap())              // Medium of the Ice Barrier
                && spellTrapActivationTurn[player] == state.turnNumber()
                && restricted(c, EffectParts.RestrictionKind.ONE_SPELL_TRAP_ACTIVATION_PER_TURN)) return false;
        if (!state.chain().isEmpty() && state.chain().top().controller() != player
                && state.chain().top().effect().type() != EffectType.CARD_ACTIVATION
                && restricted(state.chain().top().source(), EffectParts.RestrictionKind.OPPONENT_CANNOT_RESPOND_TO_EFFECTS)) return false;   // Zektarrow
        if (!state.chain().isEmpty() && state.chain().top().effect().type() == EffectType.CARD_ACTIVATION
                && opponentMayNotRespond(player, state.chain().top().source())) return false;   // Dance Princess of the Nekroz
        // effet d'une carte annulée (sous Skill Drain, un monstre peut quand même activer son effet : annulé à la résolution)
        if (e.type() != EffectType.CARD_ACTIVATION && effectsNegatedBesidesSkillDrain(c)) return false;   // Skill Drain seul : encore activable
        if (e.oncePerTurn() && softOptUsed.contains(softKey(c, e))) return false;
        if (e.key().startsWith(BORROWED) && softOptUsed.contains(c.uid + ":" + BORROWED)) return false;
        if (nameLocked(player, c)) return false;      // ex. après Sangan / Witch of the Black Forest
        if (e.hardOncePerTurn() && hardOptUsed.contains(hardKey(player, c, e))) return false;

        if (silencedByWall(player)) return false;
        if (discardNow()) return false;
        boolean openState = state.chain().isEmpty() && responseWindow == null && pendingTriggers.isEmpty();
        if (openState) summonSealed = -1;
        if (player == summonSealed) return false;   // Stellarknight Delteros
        boolean hasPriority = openState ? player == state.turnPlayer() : player == state.priorityPlayer();
        if (!hasPriority) return false;

        SpellSpeed speed = e.speedFor(c.data);
        if (!state.chain().accepts(speed)) return false;
        if (e.ignitionPhase() != null) {
            // Ignition limitée à une phase de VOTRE tour (ex. Blast Juggler en Standby Phase) : chaîne vide, à vous de jouer
            if (state.phase() != e.ignitionPhase() || player != state.turnPlayer() || !state.chain().isEmpty()
                    || !pendingTriggers.isEmpty()) return false;
        } else if (speed == SpellSpeed.ONE && !(openState && state.phase().isMain())) return false;
        // détruit au combat : n'active plus rien, sauf FLIP et « flipped face-up » (clé « flipped_… », Sylvan Komushroomo)
        if (doomed.contains(c.uid) && e.type() != EffectType.FLIP && !e.key().startsWith("flipped_")) return false;
        if (state.battleStep() == BattleStep.DAMAGE && !e.allowedInDamageStep()
                && !(c.data.isTrap() && c.data.trapType() == TrapType.COUNTER)) return false;   // un Contre-Piège le peut toujours
        if (!state.chain().isEmpty() && (c.data.isSpell() || c.data.isTrap()) && player != state.chain().top().controller()
                && state.chain().top().effect().restriction() instanceof EffectParts.Restriction nst
                && nst.kind() == EffectParts.RestrictionKind.NO_SPELL_TRAP_RESPONSE_TO_THIS_EFFECT) return false;   // Milla
        if (!state.chain().isEmpty() && e.type() == EffectType.CARD_ACTIVATION && player != state.chain().top().controller()
                && state.chain().top().effect().restriction() instanceof EffectParts.Restriction nsc
                && nsc.kind() == EffectParts.RestrictionKind.OPPONENT_NO_SPELL_TRAP_CARD_RESPONSE) return false;   // Reverse Breaker
        if (!state.chain().isEmpty() && state.chain().top().effect().restriction() instanceof EffectParts.Restriction rr
                && rr.kind() == EffectParts.RestrictionKind.NO_RESPONSE_TO_THIS_EFFECT) return false;
        if (!state.chain().isEmpty() && state.chain().top().controller() != player
                && state.chain().top().effect().restriction() instanceof EffectParts.Restriction or
                && or.kind() == EffectParts.RestrictionKind.OPPONENT_CANNOT_RESPOND_TO_THIS_EFFECT) return false;   // Fairy Knight Ingunar
        for (ChainLink l : state.chain().links())                                   // Night Beam
            if (l.controller() != player && l.targetUids().contains(c.uid) && l.effect().restriction() != null
                    && l.effect().restriction().kind() == EffectParts.RestrictionKind.TARGETS_CANNOT_RESPOND) return false;

        switch (e.type()) {
            case CARD_ACTIVATION -> {
                if (c.zone().isOnField() && c.isFaceUp()) return false;          // déjà activée
                if (c.zone() == ZoneType.GRAVEYARD && !graveSpellUsable(c)) return false;
                if (spellTrapsLocked()) return false;                            // Cold Wave
                if (!state.chain().isEmpty() && hasOwnRule(state.chain().top().source(), EffectParts.RestrictionKind.NO_CARD_ACTIVATIONS_IN_RESPONSE)) return false;   // Uria
                if (c.data.isTrap()) {
                    if (c.zone() == ZoneType.HAND) {                                 // Jetroid
                        if (!trapsFromHand(player) && !e.activateFromHand() && !restricted(c, EffectParts.RestrictionKind.TRAPS_ACTIVATE_FROM_HAND)
                                || state.player(player).freeSpellTrapZone() < 0) return false;
                    } else if (c.zone() != ZoneType.SPELL_TRAP_ZONE || c.turnPlaced() >= state.turnNumber()
                            && !restricted(c, EffectParts.RestrictionKind.ACTIVATES_THE_TURN_SET)
                            && !ownRuleAllows(c, EffectParts.RestrictionKind.ACTIVATES_THE_TURN_SET, c)) return false;   // Dimension Slice
                } else if (e.key().equals(SCALE_KEY)) {
                    if (player != state.turnPlayer() || freePendulumZone(player) < 0) return false;
                } else if (c.data.isSpell()) {
                    if (c.zone() == ZoneType.HAND) {
                        if (player != state.turnPlayer() && !(c.data.spellType() == SpellType.QUICK_PLAY
                                && restricted(c, EffectParts.RestrictionKind.QUICK_PLAY_FROM_HAND))) return false;
                        if (c.data.spellType() != SpellType.FIELD && state.player(player).freeSpellTrapZone() < 0)
                            return false;
                    } else if (c.data.spellType() == SpellType.QUICK_PLAY && c.turnPlaced() >= state.turnNumber()) {
                        return false;
                    }
                } else return false;
            }
            case IGNITION, QUICK -> {
                if (e.activateFromHand()) { if (c.zone() != ZoneType.HAND) return false; }   // « défaussez cette carte ; … »
                else if (graveSpellUsable(c)) { /* Diamond Dude : seuls ses effets « du Cimetière » arrivent ici */ }
                else if (e.key().startsWith("grave_")) { if (c.zone() != ZoneType.GRAVEYARD || player != c.owner) return false; }
                else if (!c.zone().isOnField() || !c.isFaceUp()) return false;   // monstre, ou Magie/Piège Continu face recto
            }
            default -> { return false; }
        }
        if (c.zone() == ZoneType.HAND && !canPayHandTax(player, c, false)) return false;  // Chain Energy
        if (e.type() == EffectType.CARD_ACTIVATION && spellTax(c) > 0
                && state.player(player).lifePoints() < spellTax(c) + (c.zone() == ZoneType.HAND ? handTax(c, false) : 0)) return false;
        if (effectTax(player) > 0 && state.player(player).lifePoints() < effectTax(player)) return false;
        int tax = deckSpellTax(player, c, e);
        if (tax > 0 && deckSpells(player).size() < tax) return false;                       // Tyrant's Tantrum
        Ctx ctx = new Ctx(c, player, List.of());
        if (searchForbidden(c, e) || drawForbidden(player, c, e) || !e.condition().test(ctx)) return false;
        int lp = state.player(player).lifePoints(), due = effectTax(player);
        if (due == 0) return payable(e, ctx) && e.targeting().isSatisfiable(ctx);
        state.setLifePoints(player, lp - due);          // le coût se juge avec ce qui restera après la taxe (Gravity Dragon)
        try { return payable(e, ctx) && e.targeting().isSatisfiable(ctx); } finally { state.setLifePoints(player, lp); }
    }

    /** Thunder King Rai-Oh, Mistake, Deck Lockdown : un effet qui cherche (hors déclenchement obligatoire) ne s'active pas. */
    private boolean searchForbidden(CardInstance c, EffectDefinition e) {
        Set<String> keys = com.ygocraft.engine.effect.SearchEffects.KEYS.get(c.data.id());
        boolean voluntary = !e.type().isTriggerLike() || e.optional();
        return keys != null && keys.contains(e.key()) && voluntary
                && (ruleActive(EffectParts.RestrictionKind.NO_SEARCH) || ruleActive(EffectParts.RestrictionKind.DECK_LOCKED)
                || deckAddsBlocked(c.controller()))
                || voluntary && sendsDeckToGraveyard(c, e) && cardRestrictionActive(EffectParts.RestrictionKind.NO_DECK_TO_GRAVEYARD);
    }

    /** Great Magnus : l'adversaire d'un porteur de la règle n'ajoute rien de son Deck à sa main par un effet. */
    private boolean deckAddsBlocked(int player) {
        if (!anyDeclares(EffectParts.RestrictionKind.OPPONENT_CANNOT_ADD_FROM_DECK)) return false;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || src.controller() == player || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.OPPONENT_CANNOT_ADD_FROM_DECK
                        && e.condition().test(new Ctx(src, src.controller(), List.of()))) return true;
        }
        return false;
    }

    /** Igknight Reload, Droll & Lock Bird, Protector of the Sanctuary : ce joueur ne peut pas piocher par un effet. */
    private boolean effectDrawsBlocked(int p) {
        return effectDrawLockTurn[p] == state.turnNumber() || deckToHandLockTurn == state.turnNumber() || deckAddsBlocked(p)
                || state.phase() != com.ygocraft.engine.phase.Phase.DRAW && ruleOfOpponentOf(p, EffectParts.RestrictionKind.OPPONENT_DRAWS_ONLY_IN_DRAW_PHASE);
    }

    /** Un effet de pioche (hors déclenchement obligatoire) ne s'active pas si celui qui doit piocher ne le peut pas. */
    private boolean drawForbidden(int player, CardInstance c, EffectDefinition e) {
        var d = com.ygocraft.engine.effect.DrawEffects.KEYS.get(c.data.id());
        if (d == null || !d.keys().contains(e.key()) || e.type().isTriggerLike() && !e.optional()) return false;
        return switch (d.who()) {
            case SELF -> effectDrawsBlocked(player);
            case OPP -> effectDrawsBlocked(1 - player);
            case BOTH -> effectDrawsBlocked(player) || effectDrawsBlocked(1 - player);
            case BOTH_WITH_HAND -> java.util.stream.IntStream.of(player, 1 - player)
                    .anyMatch(p -> effectDrawsBlocked(p) && state.player(p).hand().stream().anyMatch(h -> h != c));
        };
    }

    private static boolean sendsDeckToGraveyard(CardInstance c, EffectDefinition e) {
        Set<String> keys = com.ygocraft.engine.effect.DeckSendEffects.KEYS.get(c.data.id());
        return keys != null && keys.contains(e.key());
    }

    private CardInstance lpToCounter;                                        // coût en cours : LP remplacés par un Compteur
    private static final java.util.regex.Pattern PAYS_LP = java.util.regex.Pattern.compile("(?i)pay (\\d+|half)[^.;]{0,20}(Life Points|LP)");

    private CardInstance lpSubstitute(int player, CardInstance c) {
        if (!c.data.isMonster() || !PAYS_LP.matcher(c.data.text()).find()) return null;
        for (CardInstance src : state.allCards())
            if (src.zone().isOnField() && src.isFaceUp() && src.controller() == player && !effectsNegated(src)
                    && hasOwnRule(src, EffectParts.RestrictionKind.COUNTER_INSTEAD_OF_LP)
                    && ownRuleAllows(src, EffectParts.RestrictionKind.COUNTER_INSTEAD_OF_LP, c)) return src;
        return null;
    }

    /** Payable aussi sans les LP quand un Compteur peut les remplacer : le coût est alors testé comme si les LP suffisaient. */
    private boolean affordable(EffectDefinition e, Ctx ctx) {
        if (e.cost().canPay(ctx)) return true;
        if (e.cost() == EffectParts.Cost.NONE || lpSubstitute(ctx.controller(), ctx.source()) == null) return false;
        int lp = state.player(ctx.controller()).lifePoints();
        state.setLifePoints(ctx.controller(), 1_000_000);
        try { return e.cost().canPay(ctx); } finally { state.setLifePoints(ctx.controller(), lp); }
    }

    private boolean payable(EffectDefinition e, Ctx ctx) {
        return affordable(e, ctx) && !(e.cost().tributes() && ruleActive(EffectParts.RestrictionKind.NO_TRIBUTES));
    }

    private String activate(int player, Action.Activate a) {
        CardInstance c = state.card(a.uid());
        if (c == null) return E_INVALID_CARD;
        EffectDefinition e = effect(c, a.effectKey());
        if (e == null) return E_CANNOT_ACTIVATE;

        PendingTrigger trig = pendingTriggers.peek();
        boolean isTrigger = trig != null && trig.uid() == c.uid && trig.key().equals(e.key()) && trig.player() == player;
        if (!isTrigger && (!pendingTriggers.isEmpty() || !canActivate(player, c, e))) return E_CANNOT_ACTIVATE;

        Ctx ctx = new Ctx(c, player, List.of());
        boolean targetsAfterCost = e.targeting().afterCost();          // Spell Reproduction : demandées après le coût
        if (targetsAfterCost) {
            if (!a.targetUids().isEmpty()) return E_BAD_TARGETS;
        } else {
            List<CardInstance> candidates = e.targeting().candidates(ctx);
            if (a.targetUids().size() < e.targeting().min() || a.targetUids().size() > e.targeting().max()
                    || new HashSet<>(a.targetUids()).size() != a.targetUids().size())
                return E_BAD_TARGETS;
            for (int t : a.targetUids()) if (candidates.stream().noneMatch(x -> x.uid == t)) return E_BAD_TARGETS;
            if (!e.targeting().setAllowed(ctx, a.targetUids().stream().map(state::card).toList())) return E_BAD_TARGETS;
        }

        // coût avec un choix, puis déclaration : demandés AVANT toute modification du duel ; l'activation est rejouée
        // avec les réponses déjà données (dans l'ordre)
        List<CardInstance> costChosen = List.of();
        int asked = 0;
        // (le coût peut dépendre des cibles : Skull Lair bannit autant de monstres que le Niveau de la cible)
        Ctx targeted = new Ctx(c, player, a.targetUids().stream().map(state::card).toList());
        EffectParts.CostChoice choice = e.cost().choice(targeted);
        if (choice != null) {
            if (activationAnswers.size() <= asked) {
                pendingActivation = new Object[]{player, a};
                List<Integer> uids = choice.candidates().stream().map(x -> x.uid).toList();
                List<Long> shown = choice.candidates().stream().map(x -> visibleTo(player, x) ? x.data.id() : 0L).toList();
                pendingSelect = new PendingDecision.SelectCards(player, choice.promptKey(), uids, shown, choice.min(), choice.max());
                return null;
            }
            for (int uid : activationAnswers.get(asked)) {
                if (choice.candidates().stream().noneMatch(x -> x.uid == uid)) { activationAnswers.clear(); return E_BAD_SELECTION; }
            }
            costChosen = activationAnswers.get(asked++).stream().map(state::card).toList();
            if (!e.cost().chosenAllowed(targeted, costChosen)) { activationAnswers.clear(); return E_BAD_SELECTION; }
        }
        List<CardInstance> taxSpells = List.of();
        int taxed = isTrigger ? 0 : deckSpellTax(player, c, e);
        if (taxed > 0) {
            List<CardInstance> spells = deckSpells(player);
            if (spells.size() < taxed) { activationAnswers.clear(); return E_CANNOT_ACTIVATE; }
            if (activationAnswers.size() <= asked) {
                pendingActivation = new Object[]{player, a};
                pendingSelect = new PendingDecision.SelectCards(player, "ygocraft.select.spell_to_send", spells.stream().map(x -> x.uid).toList(),
                        spells.stream().map(x -> x.data.id()).toList(), taxed, taxed);
                return null;
            }
            List<Integer> answer = activationAnswers.get(asked++);
            if (answer.size() != taxed || answer.stream().anyMatch(u -> spells.stream().noneMatch(x -> x.uid == u))) {
                activationAnswers.clear(); return E_BAD_SELECTION;
            }
            taxSpells = answer.stream().map(state::card).toList();
        }
        // déclarations (une ou plusieurs : Abyssal Designator) ; costValue = index de la 1re + nb d'options × index de la 2e…
        List<EffectParts.Declaration> declarations = new ArrayList<>(e.cost().declarations(targeted).stream().filter(d -> !d.optionKeys().isEmpty()).toList());
        CardInstance lab = e.cost() == EffectParts.Cost.NONE ? null : lpSubstitute(player, c);
        if (lab != null) declarations.add(new EffectParts.Declaration("ygocraft.select.lp_or_counter",
                List.of("ygocraft.option.put_counter", "ygocraft.option.pay_lp")));
        int declared = declarations.size() == (lab == null ? 0 : 1) ? -1 : 0;
        boolean useCounter = false;
        List<String> declaredKeys = new ArrayList<>();
        for (int i = 0, radix = 1; i < declarations.size(); i++) {
            EffectParts.Declaration declaration = declarations.get(i);
            if (activationAnswers.size() <= asked) {
                pendingActivation = new Object[]{player, a};
                pendingSelect = PendingDecision.SelectCards.option(player, declaration.promptKey(), declaration.optionKeys());
                return null;
            }
            int d = activationAnswers.get(asked++).getFirst();
            if (d < 0 || d >= declaration.optionKeys().size()) { activationAnswers.clear(); return E_BAD_SELECTION; }
            if (lab != null && i == declarations.size() - 1) {
                useCounter = d == 0;
                if (!useCounter && !e.cost().canPay(targeted)) { activationAnswers.clear(); return E_BAD_SELECTION; }
                continue;
            }
            declared += d * radix;
            radix *= declaration.optionKeys().size();
            declaredKeys.add(declaration.optionKeys().get(d));
        }
        activationAnswers.clear();

        if (isTrigger) {
            pendingTriggers.poll();
            if (e.hardOncePerTurn())      // « une fois par tour » par NOM : les autres copies déclenchées en même temps tombent
                pendingTriggers.removeIf(t -> t.player() == player && t.key().equals(e.key())
                        && state.card(t.uid()) != null && state.card(t.uid()).data.id() == c.data.id());
            int hash = e.key().indexOf('#');
            if (hash > 0) {          // « Activate 1 of these effects » : une clé « groupe#nom » ; en choisir une retire les autres de la carte
                String group = e.key().substring(0, hash + 1);
                pendingTriggers.removeIf(t -> t.uid() == c.uid && t.key().startsWith(group));
            }
        }

        if (e.type() != EffectType.CARD_ACTIVATION && state.player(player).pendulumScales().contains(c))   // en zone Pendule, data = Magie
            pendulumEffects.add(new Object[]{state.turnNumber(), player, c});
        activatingFromMonsterZone = c.data.isMonster() && c.zone() == ZoneType.MONSTER_ZONE && e.type() != EffectType.CARD_ACTIVATION;
        int[] how = turnSummons.get(c.uid);                     // lu avant le coût : la carte peut quitter le Terrain
        activatingSpecialMonster = activatingFromMonsterZone && how != null && how[0] == c.incarnation() && how[2] == 1;
        int lpBefore = lpPaidThisTurn[player];                               // Cash Back : taxes d'activation comprises
        if (c.zone() == ZoneType.HAND && player != state.turnPlayer() && c.data.isSpell() && c.data.spellType() == SpellType.QUICK_PLAY)
            oncePerDuel.add(player + ":" + EffectParts.RestrictionKind.QUICK_PLAY_FROM_HAND);   // Condemned Maiden : 1 fois par Duel
        // 0) Chain Energy : 500 LP par carte activée depuis la main (vérifié dans canActivate)
        if (c.zone() == ZoneType.HAND && !isTrigger) payHandTax(player, c, false);
        if (e.type() == EffectType.CARD_ACTIVATION && spellTax(c) > 0) {                 // Clear World
            lpPaidThisTurn[player] += spellTax(c);
            changeLp(player, -spellTax(c));
        }
        int effectTax = effectTax(player);
        if (effectTax > 0) {
            lpPaidThisTurn[player] += effectTax;
            changeLp(player, -effectTax);
        }
        if (!taxSpells.isEmpty()) {
            taxSpells.forEach(x -> moveCard(x, ZoneType.GRAVEYARD, -1));
            new Ctx(c, player, List.of()).paying().shuffleDeck(player);
        }
        int damageAfterUse = e.type() == EffectType.CARD_ACTIVATION ? takeBorrowed(c) : 0;       // Graverobber
        // 1) la carte va sur le terrain / se retourne (activation d'une Magie/Piège)
        if (e.type() == EffectType.CARD_ACTIVATION) {
            PlayerState ps = state.player(player);
            if (c.zone() == ZoneType.HAND) {
                activatingFromHand = true;
                if (c.data.isTrap() && !trapsFromAttackedMonster(player)) trapFromHandTurn[player] = 0;      // Makyura : un seul Piège
                if (c.data.spellType() == SpellType.FIELD) {
                    if (ps.fieldZone() != null) moveCard(ps.fieldZone(), ZoneType.GRAVEYARD, -1);
                    moveCard(c, ZoneType.FIELD_ZONE, 0, player);
                } else if (e.key().equals(SCALE_KEY)) {
                    int zone = scaleZone >= 0 && ps.spellTrapZone(scaleZone) == null ? scaleZone : freePendulumZone(player);
                    moveCard(c, ZoneType.SPELL_TRAP_ZONE, zone, player);
                    c.setTurnPlaced(state.turnNumber());
                    events.add(new DuelEvent.PendulumScaleActivated(c.uid, player, zone));
                    scaleZone = -1;
                } else {
                    moveCard(c, ZoneType.SPELL_TRAP_ZONE, ps.freeSpellTrapZone(), player);
                }
            }
            c.setFaceUp(true);
            faceUpClock.put(c.uid, new int[]{c.incarnation(), ++clock});
        }
        // 2) OPT, 3) coût (avant « ; »), 4) maillon
        if (e.oncePerTurn()) softOptUsed.add(softKey(c, e));
        if (e.key().startsWith(BORROWED)) softOptUsed.add(c.uid + ":" + BORROWED);
        if (e.hardOncePerTurn()) hardOptUsed.add(hardKey(player, c, e));
        List<CardInstance> targets = a.targetUids().stream().map(state::card).toList();
        List<Integer> incarnations = a.targetUids().stream().map(u -> state.card(u).incarnation()).toList();
        activatingFromGraveyard = c.zone() == ZoneType.GRAVEYARD;                      // The End of Anubis : lieu d'ACTIVATION
        activatingFromHand |= c.data.isMonster() && c.zone() == ZoneType.HAND;          // Debunk : effet de monstre dans la main
        Ctx payCtx = new Ctx(c, player, targets).activationCost();
        if (declared >= 0) payCtx.costValue = declared;       // lisible pendant le paiement (Wall of Revealing Light)
        lpToCounter = useCounter ? lab : null;
        activationZone = c.zone();                            // avant le coût, qui peut faire partir la carte
        int restrictionsBefore = floatingRestrictions.size(), noBattleBefore = noBattlePhaseTurn;
        detachingCost = false;
        if (choice != null) e.cost().pay(payCtx, costChosen); else e.cost().pay(payCtx);
        activationPaidLp = lpPaidThisTurn[player] > lpBefore;
        activationOath = new Object[]{List.copyOf(floatingRestrictions.subList(restrictionsBefore, floatingRestrictions.size())),
                noBattlePhaseTurn != noBattleBefore ? noBattleBefore : null};
        lpToCounter = null;
        if (declared >= 0) {
            if (!e.cost().keepsCostValue()) payCtx.costValue = declared;
            for (String k : declaredKeys) events.add(new DuelEvent.Declared(player, k));
        }
        if (targetsAfterCost) {                               // coût payé : les cibles sont choisies maintenant
            Ctx after = new Ctx(c, player, List.of());
            after.costValue = payCtx.costValue;                     // « autant que » (Red Ogre), Piège choisi (Fake Feather)
            EffectParts.Targeting targeting = e.targeting().now(after);
            if (targeting.filter() instanceof EffectParts.PerPlayer
                    && askNextPlayer(c, e, after, new Object[]{c, e, payCtx.costValue, damageAfterUse, isTrigger, List.copyOf(events),
                            player, new ArrayList<>(List.of(state.turnPlayer(), DuelState.opponentOf(state.turnPlayer()))), new ArrayList<Integer>()}))
                return null;
            // un Matériel resté sous le monstre Xyz n'est ciblable qu'une fois détaché (Daigusto Emeral)
            List<CardInstance> cands = targeting.candidates(after).stream().filter(x -> x.zone() != ZoneType.OVERLAY).toList();
            if (targeting.required() && cands.size() >= targeting.min()) {
                pendingAfterCost = new Object[]{c, e, payCtx.costValue, damageAfterUse, isTrigger, List.copyOf(events)};
                pendingSelect = new PendingDecision.SelectCards(player, "ygocraft.select.target", cands.stream().map(x -> x.uid).toList(),
                        cands.stream().map(x -> visibleTo(player, x) ? x.data.id() : 0L).toList(), targeting.min(), targeting.max());
                return null;
            }
        }
        pushLink(player, c, e, a.targetUids(), incarnations, payCtx.costValue, damageAfterUse, isTrigger, List.of());
        return null;
    }

    /** Cibles « chaque joueur choisit » : interroge le prochain joueur qui a une candidate ; faux s'il n'y en a plus. */
    @SuppressWarnings("unchecked")
    private boolean askNextPlayer(CardInstance c, EffectDefinition e, Ctx after, Object[] pending) {
        var queue = (List<Integer>) pending[7];
        var choices = (EffectParts.PerPlayer) e.targeting().now(after).filter();
        while (!queue.isEmpty()) {
            int p = queue.removeFirst();
            List<CardInstance> cands = choices.choices().apply(after, p).stream().filter(after::canBeTargeted).toList();
            if (cands.isEmpty()) continue;
            pendingAfterCost = pending;
            pendingSelect = new PendingDecision.SelectCards(p, "ygocraft.select.target", cands.stream().map(x -> x.uid).toList(),
                    cands.stream().map(x -> visibleTo(p, x) ? x.data.id() : 0L).toList(), choices.min(), 1);
            return true;
        }
        return false;
    }

    private final List<EffectContext.Activation> activations = new ArrayList<>();

    /** {carte, effet, valeur du coût, dommages de Graverobber, déclencheur ?, événements du coût} : cibles à choisir. */
    private Object[] pendingAfterCost;

    /** Ajoute le maillon d'une activation (coût déjà payé) et donne la priorité. */
    private void pushLink(int player, CardInstance c, EffectDefinition e, List<Integer> targetUids, List<Integer> incarnations,
                          int costValue, int damageAfterUse, boolean isTrigger, List<DuelEvent> costEvents) {
        CardInstance designated = e.targeting().costCard() ? state.card(costValue) : null;
        if (designated != null) {
            targetUids = java.util.stream.Stream.concat(targetUids.stream(), java.util.stream.Stream.of(designated.uid)).toList();
            incarnations = java.util.stream.Stream.concat(incarnations.stream(), java.util.stream.Stream.of(designated.incarnation())).toList();
        }
        ChainLink link = new ChainLink(state.chain().nextNumber(), c, e, player, e.speedFor(c.data), targetUids, incarnations);
        costValues.put(link.number(), costValue);
        if (e.cost() != EffectParts.Cost.NONE) {                          // Engraver of the Mark
            var declared = e.cost().declarations(new Ctx(c, player, List.of()));
            if (declared.size() == 1 && declared.getFirst().promptKey().equals("ygocraft.select.declare_name"))
                declaredNameLinks.put(link.number(), declared.getFirst().optionKeys());
        }
        if (activationPaidLp) lpCostLinks.add(link.number()); else lpCostLinks.remove(link.number());
        activationPaidLp = false;
        if (detachingCost) detachCostLinks.add(link.number()); else detachCostLinks.remove(link.number());
        detachingCost = false;
        if (activationOath != null) oaths.put(link.number(), activationOath); else oaths.remove(link.number());
        activationOath = null;
        CardInstance now = state.card(c.uid);
        linkOrigins.put(link.number(), new Object[]{activationZone == null ? c.zone() : activationZone, now == null ? -1 : now.incarnation()});
        activationZone = null;
        if (activatingFromGraveyard) graveyardLinks.add(link.number());
        activatingFromGraveyard = false;
        if (activatingFromHand) handLinks.add(link.number());
        if (isTrigger && normalSummonTriggers.remove(c.uid + ":" + e.key())) normalSummonLinks.add(link.number());
        else normalSummonLinks.remove(link.number());                      // numéro réutilisé par une nouvelle chaîne
        if (isTrigger && specialSummonTriggers.remove(c.uid + ":" + e.key())) specialSummonLinks.add(link.number());
        else specialSummonLinks.remove(link.number());
        activatingFromHand = false;
        if (activatingFromMonsterZone) fieldMonsterLinks.add(link.number());
        else fieldMonsterLinks.remove(link.number());
        activatingFromMonsterZone = false;
        if (activatingSpecialMonster) specialMonsterLinks.add(link.number());
        else specialMonsterLinks.remove(link.number());
        if (damageAfterUse > 0) linkDamage.put(link.number(), damageAfterUse);
        noteActivation(link);
        if (isTrigger) state.chain().pushSimultaneous(link); else state.chain().push(link);
        if (e.type() == EffectType.CARD_ACTIVATION && (spellCard(c, e) || c.data.isTrap()))
            spellTrapActivationTurn[player] = state.turnNumber();
        events.add(new DuelEvent.ChainLinkAdded(link.number(), c.uid, e.key(), player));
        activations.removeIf(a -> a.turn() != state.turnNumber());
        activations.add(new EffectContext.Activation(state.turnNumber(), player, c.uid,
                e.type() == EffectType.CARD_ACTIVATION && (spellCard(c, e) || c.data.isTrap()), c.data, false));
        chainLinks = link.number();
        chainRepeatedName |= chainNames.contains(c.data.name());
        chainNames.add(c.data.name());
        if (chainLinks >= 2 && state.phase() == Phase.MAIN1) mainPhase1ChainTurn = state.turnNumber();
        CardInstance gardna = faceDownSpellShield(link);
        if (gardna != null) shieldedLinks.put(link.number(), gardna);

        if (pendingTriggers.isEmpty()) {
            state.setPriority(DuelState.opponentOf(player));
            state.setConsecutivePasses(0);
            if (responseWindow == null) {                     // chaîne ouverte librement : « ce qui vient de se passer »
                responseWindow = "chain";                     // = cette activation, pas l'Invocation d'avant (Torrential Tribute)
                if (!isTrigger) {                             // un effet déclenché garde ce qui l'a déclenché
                    List<DuelEvent> all = new ArrayList<>(costEvents);
                    all.addAll(events);
                    recentEvents = List.copyOf(all);
                }
            }
        }
        chainMandatoryResponses();
    }

    /** Un déclencheur facultatif ; ou une option d'un « Activate 1 of these effects » obligatoire tant qu'il en reste une autre (Cyber Raider). */
    private boolean skippable(PendingTrigger t, EffectDefinition e) {
        int hash = e.key().indexOf('#');
        return e.optional() || hash > 0 && pendingTriggers.stream().anyMatch(o -> o != t && o.uid() == t.uid()
                && o.key().startsWith(e.key().substring(0, hash + 1)));
    }

    private String pass(int player) {
        if (!pendingTriggers.isEmpty()) {
            PendingTrigger t = pendingTriggers.peek();
            if (t.player() != player) return E_NO_PRIORITY;
            if (!skippable(t, effect(state.card(t.uid()), t.key()))) return E_CANNOT_ACTIVATE;
            pendingTriggers.poll();
            afterTriggersPlaced(player);
            return null;
        }
        boolean windowOpen = responseWindow != null || !state.chain().isEmpty();
        if (!windowOpen) return E_WRONG_PHASE;                       // en état ouvert : utiliser NextPhase
        if (player != state.priorityPlayer()) return E_NO_PRIORITY;
        events.add(new DuelEvent.PriorityPassed(player));
        state.setConsecutivePasses(state.consecutivePasses() + 1);

        if (state.chain().isEmpty()) {
            // fenêtre de phase : le joueur du tour passe, puis l'adversaire peut encore répondre
            if (windowPassesNeeded >= 2 && state.consecutivePasses() < 2) state.setPriority(DuelState.opponentOf(player));
            else closeResponseWindow();                              // personne n'a répondu
        } else if (state.consecutivePasses() >= 2) {
            resolveChain();
        } else {
            state.setPriority(DuelState.opponentOf(player));
        }
        return null;
    }

    /**
     * Une Invocation n'est réussie qu'une fois passée la fenêtre où elle peut être annulée : tant qu'un joueur peut
     * l'annuler, les déclencheurs (obligatoires compris) attendent ; l'Invocation annulée, ceux qu'elle avait causés
     * sont perdus.
     */
    private void holdOrReleaseTriggers() {
        boolean summonWindow = state.chain().isEmpty() && responseWindow != null && responseWindow.startsWith("summon:");
        boolean positionPending = pendingPositionUid >= 0 || !pendulumArrivals.isEmpty();                  // Invocation par procédure : fenêtre à venir
        if (heldTriggers.isEmpty()) {
            if (pendingTriggers.isEmpty() || !positionPending && !(summonWindow && summonNegatorAvailable())) return;
            negatedSummons.clear();
            heldTriggers.addAll(pendingTriggers);
            pendingTriggers.clear();
        }
        if (positionPending || pendingSelect != null || !state.chain().isEmpty()
                || summonWindow && summonNegatorAvailable()) return;
        heldTriggers.removeIf(t -> negatedSummons.contains(summonTriggers.getOrDefault(t, -1)));
        pendingTriggers.addAll(heldTriggers);
        heldTriggers.clear();
        summonTriggers.clear();
        segoc();
    }

    private boolean summonNegatorAvailable() {
        for (int p = 0; p < 2; p++)
            for (CardInstance c : state.allCards())
                for (EffectDefinition e : effectsOf(c))
                    if (e.monsterThreat() == EffectParts.MonsterThreat.NEGATED_MONSTER && canActivate(p, c, e)) return true;
        return false;
    }

    /**
     * Un déclencheur en attente peut devenir impossible avant d'être placé (sa seule cible a quitté le Terrain, son coût
     * n'est plus payable) : il ne s'active pas. Sans cela, un déclencheur obligatoire bloquerait le duel.
     */
    private void dropImpossibleTriggers() {
        boolean dropped = false;
        while (!state.isOver() && pendingSelect == null && !pendingTriggers.isEmpty()) {
            PendingTrigger t = pendingTriggers.peek();
            CardInstance c = state.card(t.uid());
            EffectDefinition e = c == null ? null : effect(c, t.key());
            if (e != null) {
                Ctx ctx = new Ctx(c, t.player(), List.of());
                if (e.targeting().isSatisfiable(ctx) && payable(e, ctx)) break;
            }
            pendingTriggers.poll();
            dropped = true;
        }
        if (dropped) afterTriggersPlaced(state.turnPlayer());
    }

    /** Un déclencheur en attente peut encore être placé (voir {@link #dropImpossibleTriggers}). */
    private boolean triggerPlaceable(PendingTrigger t) {
        CardInstance c = state.card(t.uid());
        EffectDefinition e = c == null ? null : effect(c, t.key());
        if (e == null) return false;
        if (t.player() == summonSealed && skippable(t, e)) return false;   // Stellarknight Delteros : les déclencheurs obligatoires passent
        Ctx ctx = new Ctx(c, t.player(), List.of());
        return e.targeting().isSatisfiable(ctx) && payable(e, ctx);
    }

    private void afterTriggersPlaced(int lastPlayer) {
        if (!pendingTriggers.isEmpty()) return;
        if (state.chain().isEmpty()) {
            if (endPhaseNow || endMainNow) { finishChain(); return; }   // Neko Mane King, Grand Horn : la phase finit
            if (responseWindow == null) closeResponseWindow();
        } else {
            state.setPriority(DuelState.opponentOf(state.chain().top().controller()));
            state.setConsecutivePasses(0);
            if (responseWindow == null) responseWindow = "chain";
        }
    }

    // ---------------------------------------------------------------- choix pendant la résolution

    /** Levée par {@link Ctx#select} quand le joueur doit encore choisir : la résolution est suspendue. */
    private static final class NeedSelection extends RuntimeException {
        final PendingDecision.SelectCards request;
        NeedSelection(PendingDecision.SelectCards request) { super(null, null, false, false); this.request = request; }
    }

    private ChainLink resolving;                              // maillon en cours de résolution (suspendu sur un choix)
    private final Set<Integer> excavatedNow = new HashSet<>();        // cartes excavées par ce maillon, encore dans le Deck
    private final Map<Integer, Integer> excavatedSent = new HashMap<>();   // uid → incarnation au Cimetière
    private Set<Long> deferredImmune = Set.of();              // cartes que l'effet différé en cours ne touche pas (Confronting the "C")
    private CardInstance deferredActivator;                   // monstre dont l'effet activé a posé l'effet différé en cours

    private static long lifeKey(CardInstance c) { return (long) c.uid << 32 | c.incarnation(); }
    private int effectActor = -1;                             // joueur dont un effet SANS chaîne agit (observateurs, différés)

    private void asEffectOf(int player, Runnable effect) {
        int before = effectActor;
        effectActor = player;
        effect.run();
        effectActor = before;
    }
    private ChainLink continuation;                           // Double Spell : effet copié, résolu juste après son maillon
    private Runnable continuationCost;                        // … et son coût, payé juste avant
    private final Set<Integer> checkingCopies = new HashSet<>();   // Double Spell : Magies en cours de vérification (pas de boucle)
    private List<List<Integer>> answers = new ArrayList<>();  // choix déjà faits pour ce maillon (rejoués dans l'ordre)
    private PendingDecision.SelectCards pendingSelect;
    private int pendingPositionUid = -1;
    private boolean normalDrawPending;
    private final Map<CardInstance, Boolean> leftFieldFaceUp = new java.util.IdentityHashMap<>();   // Serpentine Princess
    private final Map<CardInstance, BattlePosition> leftFieldPosition = new java.util.IdentityHashMap<>();
    private final Map<CardInstance, Integer> leftFieldLevel = new java.util.IdentityHashMap<>();
    private final Set<CardInstance> leftFieldScale = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());   // Deskbot 005
    private final Map<CardInstance, ZoneType> leftFieldZone = new HashMap<>();   // Artifacts : « Posée en Zone M/P »
    private final Map<CardInstance, Integer> leftFieldMaterials = new java.util.IdentityHashMap<>();   // Heart-eartH Dragon
    /** Carte qui a quitté le Terrain en étant équipée → son contrôleur à ce moment (Morale Boost). */
    private final Map<CardInstance, Integer> leftFieldEquipped = new java.util.IdentityHashMap<>();
    private final Map<CardInstance, Integer> leftFieldEquips = new java.util.IdentityHashMap<>();     // monstre → nombre d'Équipements
    /** Équipement envoyé par la règle après le départ de son monstre (EDOPro : REASON_LOST_TARGET, plus de cible) (Elma). */
    private final Map<CardInstance, List<CardData>> leftFieldEquipSpells = new java.util.IdentityHashMap<>();   // monstre → ses Magies d'Équipement
    private final Set<CardInstance> leftFieldEquippedMonsters = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private final Map<CardInstance, Integer> leftFieldHolder = new java.util.IdentityHashMap<>();   // Équipement parti → uid du porteur
    private final Set<CardInstance> leftFieldLostTarget = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private boolean lostTargetRule;
    private final Map<CardInstance, Integer> leftFieldAtk = new java.util.IdentityHashMap<>();   // Infernal Flame Vixen
    private final Map<CardInstance, Integer> leftFieldController = new java.util.IdentityHashMap<>();  // Ojama Trio
    private final Map<CardInstance, MonsterRace> leftFieldRace = new HashMap<>();   // Type au départ du Terrain (Alien Brain)
    private final Map<CardInstance, Boolean> leftFieldWater = new HashMap<>();      // EAU au départ du Terrain (Torrential Reborn)
    private final Map<CardInstance, Boolean> leftFieldWind = new HashMap<>();       // VENT au départ du Terrain (Raiza the Mega Monarch)
    private final Set<CardInstance> leftFieldTuner = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());   // Black Potan
    private final Set<CardInstance> leftFieldNegated = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>()); // Puddingcess
    private final Map<Integer, int[]> turnOtherGraves = new HashMap<>();   // envoyée au Cimetière d'ailleurs que d'une zone Monstre : uid → {incarnation, tour}
    private final Map<Integer, Integer> effectDestroyer = new HashMap<>();   // uid détruit → uid de la carte dont l'effet l'a détruit
    private final Map<Integer, int[]> pendulumShielded = new HashMap<>();   // uid → {incarnation, tour}
    private final Map<Integer, int[]> destroyers = new HashMap<>();   // uid → {incarnation après la destruction, joueur} (Balloon Lizard)
    private final Map<Integer, int[]> turnMonsterGraves = new HashMap<>();   // uid → {incarnation au Cimetière, tour, contrôleur, propriétaire} (A Deal with Dark Ruler)
    private final Map<Integer, int[]> turnDestroyed = new HashMap<>();    // uid → {incarnation au Cimetière, tour}
    private final Set<String> oncePerDuel = new HashSet<>();               // « joueur:clé »
    private final List<Object[]> drawPhaseEffects = new ArrayList<>();      // {joueur qui pioche, tour, carte, clé ou Resolution, contrôleur}
    private final Map<Integer, int[]> procedureLinks = new HashMap<>();     // monstre (uid) → {matériel uid, incarnation}
    private final Map<Integer, Set<Integer>> attackedTargets = new HashMap<>();   // Asura Priest : attaquant → cibles ce tour
    private int[] pendingPatrician;                                          // {attaquant, joueur, étape} : cible choisie par l'adversaire                            // Draw Phase : pioche normale pas encore faite
    private final Map<Integer, int[]> turnFlips = new HashMap<>();   // uid → {incarnation, tour} : retourné face recto
    private final Map<Integer, int[]> tributedFor = new HashMap<>(); // Sacrifié (uid) → {incarnation au Cimetière, uid invoqué}
    private final Map<Integer, Object[]> permanentNames = new HashMap<>();     // uid → {incarnation, nom} (The Tyrant Neptune)
    private final Map<Integer, List<long[]>> gainedEffects = new HashMap<>();   // uid → {incarnation, tour, id de la carte imitée}
    private final int[] halvedEffectDamage = {-1, -1}, effectDamageCount = new int[2];
    /** « The first battle or effect damage this turn becomes doubled » : tour et nombre de doublements en attente, par joueur. */
    private final int[] doubledNextTurn = {-1, -1}, doubledNextCount = new int[2];

    /** Dommages que {@code player} va recevoir, doublés s'ils sont les premiers depuis l'effet (une fois par effet). */
    private int firstDamageDoubled(int player, int amount) {
        if (amount <= 0 || doubledNextTurn[player] != state.turnNumber()) return amount;
        doubledNextTurn[player] = -1;
        return amount << doubledNextCount[player];
    }
    private final int[] reflectedEffectDamage = {-1, -1};                  // Extra Veiler : tour concerné
    private int effectDamageTurn = -1;
    private final Map<Integer, int[]> ritualCounts = new HashMap<>();   // Monstre Rituel : uid → {incarnation, matériels}
    private final Map<Integer, Integer> negatedVictims = new HashMap<>();   // détruit au combat, effets annulés : uid → incarnation
    private List<DuelEvent> procedureSummonEvents = List.of();      // Invocation par procédure en attente de sa position                       // Invocation par procédure : position à choisir (puis fenêtre)
    private Object[] pendingActivation;                       // {joueur, Action.Activate} en attente du choix de son coût
    private final List<List<Integer>> activationAnswers = new ArrayList<>();   // réponses déjà données (coût, déclaration)
    private final Map<Integer, Integer> costValues = new HashMap<>();    // n° de maillon → valeur retenue par le coût
    private final Set<Integer> negatedLinks = new HashSet<>();         // n° de maillons annulés (Contre-Pièges)
    private boolean activatingFromGraveyard;
    private final Set<Integer> handLinks = new HashSet<>();        // n° de maillons : cartes activées depuis la main
    private boolean detachingCost;
    private final Set<Integer> detachCostLinks = new HashSet<>();  // n° de maillons activés en détachant leurs propres Matériels
    private final Set<Integer> lpCostLinks = new HashSet<>();      // n° de maillons activés en payant des LP (Cash Back)
    private final Map<Integer, Object[]> oaths = new HashMap<>();      // n° de maillon → {restrictions posées au coût, noBattlePhaseTurn d'avant ou null}
    private Object[] activationOath;
    private final Map<Integer, Object[]> linkOrigins = new HashMap<>();   // n° de maillon → {zone d'activation, incarnation après le coût}
    private boolean activationPaidLp;
    private ZoneType activationZone;
    private boolean activatingFromHand;
    private final Set<Integer> graveyardLinks = new HashSet<>();   // n° de maillons activés depuis le Cimetière
    private final Set<Integer> negatedEffectLinks = new HashSet<>();   // n° de maillons dont l'EFFET est annulé (Jar Robber)
    private final List<Object[]> tempMods = new ArrayList<>();          // {carte, incarnation, atk (ou ATK d'origine remplacée), def, échéance, tour}
    private final boolean[] noBattleDamage = new boolean[2];
    private final boolean[] halvedBattleDamage = new boolean[2];
    private final int[] halvedBattleTurn = {-1, -1};                                 // tour (Star Seraph Sentry)
    private int chainAttacker = -1;                                                   // Chimera Clad : « in a row »
    private final int[] halvedAllDamage = {-1, -1};                                  // tour (Damage Diet)
    private final int[] nextBattleDamageZero = new int[2];      // Mistral : tour où le prochain dommage de combat vaut 0
    private final int[] firstVictimSaved = new int[2];          // Silverwind : dernier tour où ce joueur a sauvé un monstre
    /** uid -> tour du dernier Sacrifice (tout / par un effet). */
    private final java.util.Map<Integer, Integer> tributedAt = new java.util.HashMap<>(), effectTributedAt = new java.util.HashMap<>();
    private final Set<String> usedWhileFaceUp = new HashSet<>();        // « uid:incarnation:clé »

    private void resolveChain() {
        summonSealed = -1;   // toutes les activations de la chaîne sont faites ; une Invocation pendant la résolution scelle la suivante
        continueResolving();
    }

    /**
     * Un maillon se résout sur son propre thread virtuel : tant que le duel n'est pas modifié, un choix se fait par rejeu
     * (voir {@link #continueResolving}) ; après une modification, le thread ATTEND la réponse et reprend là où il en était.
     * Le thread principal est bloqué tant que celui-ci travaille (jamais les deux à la fois) ; un duel abandonné en pleine
     * question est ramassé avec son thread.
     */
    private static final class LinkRun {
        final SynchronousQueue<Object> out = new SynchronousQueue<>();           // Boolean, question ou exception
        final SynchronousQueue<List<Integer>> in = new SynchronousQueue<>();     // réponse du joueur
        Thread thread;
        boolean paused;                                                          // a déjà attendu : plus de rejeu possible

        static <T> void put(SynchronousQueue<T> q, T value) {
            try { q.put(value); } catch (InterruptedException e) { throw new IllegalStateException(e); }
        }
        static <T> T take(SynchronousQueue<T> q) {
            try { return q.take(); } catch (InterruptedException e) { throw new IllegalStateException(e); }
        }

        /** Depuis le maillon : pose la question et attend la réponse. */
        List<Integer> ask(PendingDecision.SelectCards request) {
            paused = true;
            put(out, request);
            return take(in);
        }
    }

    private LinkRun linkRun;                                    // maillon en cours d'exécution ou en attente d'une réponse

    private boolean onLinkThread() { return linkRun != null && linkRun.thread == Thread.currentThread(); }

    /** Lance (ou reprend avec {@code answer}) le maillon ; faux s'il attend un choix. */
    private boolean runLink(ChainLink link, List<Integer> answer) {
        LinkRun run = linkRun;
        if (answer == null) {
            run = linkRun = new LinkRun();
            LinkRun r = run;
            run.thread = Thread.ofVirtual().unstarted(() -> {
                Object result;
                try { result = resolveLink(link); } catch (Throwable t) { result = t; }
                LinkRun.put(r.out, result);
            });
            run.thread.start();
        } else LinkRun.put(run.in, answer);
        Object result = LinkRun.take(run.out);
        if (result instanceof PendingDecision.SelectCards question) {
            pendingSelect = question;
            return false;
        }
        linkRun = null;
        if (result instanceof RuntimeException x) throw x;
        if (result instanceof Error x) throw x;
        return (Boolean) result;
    }

    /**
     * Résout la chaîne maillon par maillon. Si un effet demande un choix ({@link EffectContext#select}), la résolution
     * s'arrête ; quand le joueur a répondu, l'effet est REJOUÉ depuis le début avec les réponses déjà données.
     * Après une modification du duel on ne rejoue plus : le maillon attend la réponse sur place (voir {@link LinkRun}).
     * Les scripts choisissent quand même AVANT de modifier, sauf si le texte dit le contraire.
     */
    private void continueResolving() {
        while (resolving != null || !state.chain().isEmpty()) {
            if (resolving == null) {
                excavatedNow.clear();
            resolving = state.chain().pop();
                answers = new ArrayList<>();
                handLooksDone.clear();
                monsterTaxDone.clear();
            }
            List<Integer> answer = linkRun == null ? null : answers.removeLast();   // reprise après une question tardive
            if (answer == null && (askHandLook(resolving) || askMonsterTax(resolving))) return;
            if (!runLink(resolving, answer)) return;          // en attente d'un choix
            resolving = continuation;                         // Double Spell : la Magie copiée se résout dans la foulée
            continuation = null;
            answers = new ArrayList<>();
            if (continuationCost != null) { continuationCost.run(); continuationCost = null; }
        }
        finishChain();
    }

    private final Set<Integer> handLooksDone = new HashSet<>();         // Machina Fortress : déjà fait pour ce maillon
    private CardInstance pendingHandLook;

    private final Set<Integer> monsterTaxDone = new HashSet<>();        // General Raiho : cartes déjà interrogées pour ce maillon
    private CardInstance pendingMonsterTax;
    private final Set<Integer> fieldMonsterLinks = new HashSet<>();      // n° de maillons activés par un monstre depuis la Zone Monstre
    private boolean activatingFromMonsterZone, activatingSpecialMonster;
    private final Set<Integer> specialMonsterLinks = new HashSet<>();    // … dont le monstre était Invoqué Spécialement

    /**
     * General Raiho of the Ice Barrier : à la résolution d'un effet activé par un monstre du Terrain adverse, son contrôleur
     * défausse 1 carte (son choix) ou l'effet est annulé.
     */
    private boolean askMonsterTax(ChainLink link) {
        if (!fieldMonsterLinks.contains(link.number()) || !anyDeclares(EffectParts.RestrictionKind.OPPONENT_MONSTER_EFFECTS_TAXED)
                || cannotBeNegated(link.source()) || negatedLinks.contains(link.number()) || negatedEffectLinks.contains(link.number())) return false;
        for (CardInstance c : List.copyOf(state.allCards())) {
            if (c.controller() == link.controller() || c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()
                    || !hasOwnRule(c, EffectParts.RestrictionKind.OPPONENT_MONSTER_EFFECTS_TAXED) || effectsNegated(c)
                    || !monsterTaxDone.add(c.uid)) continue;
            List<CardInstance> hand = state.player(link.controller()).hand();
            if (hand.isEmpty() || cardRestrictionActive(EffectParts.RestrictionKind.NO_DISCARD_COSTS)) {
                negatedEffectLinks.add(link.number());
                return false;
            }
            pendingMonsterTax = c;
            pendingSelect = new PendingDecision.SelectCards(link.controller(), "ygocraft.select.discard_or_negate",
                    hand.stream().map(x -> x.uid).toList(), hand.stream().map(x -> x.data.id()).toList(), 0, 1);
            return true;
        }
        return false;
    }

    /**
     * « Before resolving an opponent's monster effect that targets this face-up card, look at your opponent's hand and discard
     * 1 card from their hand » : la question est posée au contrôleur de la carte ciblée ; la résolution reprend après.
     */
    private boolean askHandLook(ChainLink link) {
        if (!link.source().data.isMonster() || link.effect().type() == EffectType.CARD_ACTIVATION) return false;
        for (int i = 0; i < link.targetUids().size(); i++) {
            CardInstance t = state.card(link.targetUids().get(i));
            if (t == null || t.zone() != ZoneType.MONSTER_ZONE || !t.isFaceUp() || t.controller() == link.controller()
                    || link.targetIncarnations().size() > i && t.incarnation() != link.targetIncarnations().get(i)
                    || !hasOwnRule(t, EffectParts.RestrictionKind.LOOKS_AT_HAND_WHEN_TARGETED) || effectsNegated(t)
                    || !handLooksDone.add(t.uid)) continue;
            List<CardInstance> hand = state.player(link.controller()).hand();
            if (hand.isEmpty()) continue;
            pendingHandLook = t;
            pendingSelect = new PendingDecision.SelectCards(t.controller(), "ygocraft.select.discard_opponent",
                    hand.stream().map(c -> c.uid).toList(), hand.stream().map(c -> c.data.id()).toList(), 1, 1);
            return true;
        }
        return false;
    }

    /** Ms. Judge : cartes face recto adverses présentes à l'activation de ce maillon. */
    private final Map<ChainLink, Map<Integer, Integer>> coinWitnesses = new java.util.IdentityHashMap<>();
    private final Object[] coinUsed = new Object[2];                             // par joueur : {tour, maillon}
    /** Effets de monstre activés ce tour (joueur, bit d'Attribut, maillon) ; une activation annulée ne compte pas (Shopina). */
    private final List<int[]> monsterActivations = new ArrayList<>();

    private void noteActivation(ChainLink link) {
        CardInstance src = link.source();
        if (src.data.isMonster() && !link.effect().key().startsWith(PEND) && !link.effect().key().equals(SCALE_KEY)) {
            int bits = 0;
            Ctx ctx = new Ctx(src, link.controller(), List.of());
            for (var a : com.ygocraft.engine.card.Attribute.values()) if (ctx.hasAttribute(src, a)) bits |= 1 << a.ordinal();
            monsterActivations.add(new int[]{state.turnNumber(), link.controller(), bits, link.number()});
        }
        if (!anyDeclares(EffectParts.RestrictionKind.COIN_NEGATES_OPPONENT_EFFECT)) return;
        Map<Integer, Integer> seen = new java.util.LinkedHashMap<>();                 // uid → incarnation
        for (CardInstance j : state.player(1 - link.controller()).monsters())
            if (j.isFaceUp() && mayDeclare(j, EffectParts.RestrictionKind.COIN_NEGATES_OPPONENT_EFFECT)) seen.put(j.uid, j.incarnation());
        coinWitnesses.put(link, seen);
    }

    /** Ms. Judge : 1re candidate (face recto depuis l'activation, non annulée, pas déjà utilisée ce tour) ; 2 Face = annule. */
    private boolean coinNegates(ChainLink link, Ctx rctx) {
        Map<Integer, Integer> seen = coinWitnesses.get(link);
        if (seen == null) return false;
        for (var w : seen.entrySet()) {
            CardInstance j = state.card(w.getKey());
            if (j == null || j.incarnation() != w.getValue() || j.zone() != ZoneType.MONSTER_ZONE || !j.isFaceUp() || j.controller() == link.controller() || effectsNegated(j)) continue;
            int p = j.controller();
            if (coinUsed[p] instanceof Object[] u && (int) u[0] == state.turnNumber()) {
                if (u[1] != link) continue;
                rctx.answerIndex = (int) u[3];        // maillon relancé après un choix de l'effet : mêmes pièces, déjà annoncées
                return (boolean) u[2];
            }
            List<Boolean> coins = rctx.tossCoinsFor(p, 2);
            boolean negate = coins.get(0) && coins.get(1);
            coinUsed[p] = new Object[]{state.turnNumber(), link, negate, rctx.answerIndex};
            return negate;
        }
        return false;
    }

    /** Un maillon dont l'effet est remplacé reste vu par les mêmes témoins. */
    private void replaceLink(ChainLink old, ChainLink now) {
        state.chain().replace(old, now);
        var seen = coinWitnesses.remove(old);
        if (seen != null) coinWitnesses.put(now, seen);
    }

    private boolean resolveLink(ChainLink link) {
        CardInstance src = link.source();
        EffectDefinition e = link.effect();
        boolean isCardActivation = e.type() == EffectType.CARD_ACTIVATION;
        // détruite en chaîne avant sa résolution : une Magie Normale / Jeu-Rapide / Rituelle ou un Piège Normal / Contre
        // se résout quand même (Dust Tornado détruit, il n'annule pas) ; une carte qui doit rester face recto
        // (Continue, Équipement, Terrain, Piège Continu) ne se résout pas
        boolean fizzled = negatedLinks.contains(link.number())                 // activation annulée (Contre-Piège)
                || (isCardActivation && staysFaceUpType(src) && !(src.zone().isOnField() && src.isFaceUp()))
                // cible choisie après le coût, mais le coût a fait partir la seule cible (Charmer envoyé : son monstre volé est rendu)
                || (e.targeting().afterCost() && e.targeting().min() > 0 && link.targetUids().isEmpty());
        if (negatedLinks.contains(link.number()))
            monsterActivations.removeIf(a -> a[0] == state.turnNumber() && a[3] == link.number() && a[1] == link.controller());
        // effet d'une Magie/d'un Piège annulé sur le Terrain (Imperial Order, Jinzo…) : il ne se résout pas
        boolean proof = cannotBeNegated(src) || unnegatable(link);
        boolean monsterSource = src.data.isMonster() && !e.key().startsWith(PEND) && !e.key().equals(SCALE_KEY);
        boolean effectNegated = !fizzled && !proof && (flipEffectsNegated(src) || (!monsterSource && effectsNegated(src)) || pendulumZoneNegated(src)
                || skillDrained(src)                                                  // monstre encore face recto sur le Terrain
                || src.zone() == ZoneType.MONSTER_ZONE && negatedVictims.getOrDefault(src.uid, -1) == src.incarnation()   // negateEffects (Defenders Intersect)
                || negatedEffectLinks.contains(link.number()));                       // Jar Robber
        // Magie / Piège qui cible une carte protégée (Freed, Frontier Wiseman, Tyrant Dragon) : effet annulé, carte détruite
        if (!fizzled && !effectNegated && !proof && targetsProtectedCard(link)) {
            effectNegated = true;
            annulScale(link);
            events.add(new DuelEvent.ActivationNegated(link.number(), src.uid, -1, isCardActivation ? link.controller() : -1));
            if (src.zone().isOnField()) new Ctx(src, link.controller(), List.of()).destroy(src);
        }
        CardInstance gardna = fizzled || effectNegated || proof ? null : shieldedLinks.get(link.number());
        if (gardna != null) {                                                        // Mid Shield Gardna
            effectNegated = true;
            annulScale(link);
            events.add(new DuelEvent.ActivationNegated(link.number(), src.uid, -1, isCardActivation ? link.controller() : -1));
            Ctx g = new Ctx(gardna, gardna.controller(), List.of());
            if (src.zone().isOnField()) g.sendToGraveyard(src);
            g.changePosition(gardna, BattlePosition.FACE_UP_DEFENSE);
        }
        if (!fizzled && !effectNegated && !proof && keptSpellNegated(link)) {   // Silent Swordsman LV3, Rare Metalmorph
            effectNegated = true;
            annulScale(link);
            events.add(new DuelEvent.ActivationNegated(link.number(), src.uid, -1, isCardActivation ? link.controller() : -1));
        }
        if (!fizzled && !effectNegated && !proof && monsterEffectTargetsProtected(link)) effectNegated = true;   // Chaos Command Magician
        if (!fizzled && !effectNegated && !proof && targetedUnderSkillPrisoner(link)) effectNegated = true;
        if (!fizzled && !effectNegated && !proof && monsterSource && (src.zone() == ZoneType.MONSTER_ZONE || src.zone() == ZoneType.GRAVEYARD)
                && restricted(src, EffectParts.RestrictionKind.NEGATE_ACTIVATED_MONSTER_EFFECTS)) effectNegated = true;
        if (!fizzled && !effectNegated && !proof && monsterSource && e.type() != EffectType.CARD_ACTIVATION
                && restricted(src, EffectParts.RestrictionKind.NEGATE_ACTIVATIONS_ANYWHERE)) effectNegated = true;
        if (!fizzled && !effectNegated && !proof && graveyardEffectNegated(link)) effectNegated = true;          // The End of Anubis
        if (!fizzled && !effectNegated && !proof && opponentNegates(link, EffectParts.RestrictionKind.NEGATE_OPPONENT_ACTIVATIONS)) effectNegated = true;   // Cyber Blader
        if (!fizzled && state.phase() == Phase.BATTLE && negatedByEquipInBattle(link, !proof && !effectNegated)) {
            effectNegated = true;
            annulScale(link);
            events.add(new DuelEvent.ActivationNegated(link.number(), src.uid, -1, isCardActivation ? link.controller() : -1));
        }
        if (!fizzled && !effectNegated && !proof && src.data.isTrap() && src.zone() == ZoneType.SPELL_TRAP_ZONE
                && anyDeclares(EffectParts.RestrictionKind.NEGATE_ONE_OPPONENT_TRAP_PER_TURN) && negatesTrapOnce(link)) {
            effectNegated = true;                                                            // ZW - Eagle Claw
            annulScale(link);
            events.add(new DuelEvent.ActivationNegated(link.number(), src.uid, 1 - link.controller()));
        }
        if (!fizzled && !effectNegated && !proof && anyDeclares(EffectParts.RestrictionKind.NEGATES_RESOLVING_THEN_SENT))
            effectNegated = negatedByScale(src);                                             // Abyss-scale : annule puis part au Cimetière
        if (!fizzled && !proof && opponentNegates(link, EffectParts.RestrictionKind.NEGATE_AND_DESTROY_OPPONENT_ACTIVATIONS)) {   // The Fabled Unicore
            effectNegated = true;
            annulScale(link);
            events.add(new DuelEvent.ActivationNegated(link.number(), src.uid, 1 - link.controller(), isCardActivation ? link.controller() : -1));
            if (src.zone().isOnField()) new Ctx(src, link.controller(), List.of()).destroy(src);
        }
        if (!fizzled && !effectNegated) {
            List<CardInstance> targets = link.targetUids().stream().map(state::card).toList();
            try {
                Ctx rctx = new Ctx(src, link.controller(), targets, answers).expect(link.targetUids(), link.targetIncarnations());
                rctx.costValue = costValues.getOrDefault(link.number(), 0);
                if (diceProtects(link, rctx)) effectNegated = true;                          // Archfiends : dé de protection
                else if (!proof && negatedByTargetedScale(link, rctx)) effectNegated = true;   // Échelles Dinomist
                else if (!proof && coinNegates(link, rctx)) effectNegated = true;            // Ms. Judge
                else {
                    rctx.eventsAtStart = events.size();            // le dé de protection n'empêche pas une question de l'effet (Bark of Dark Ruler)
                    e.resolution().resolve(rctx);
                }
                if (rctx.then != null) {                  // « …, then … » : suite résolue juste après, avec ses propres choix
                    stepBreaks.add(events.size());
                    continuation = new ChainLink(link.number(), src, EffectDefinition.builder(e.key(), e.type()).resolve(rctx.then).build(),
                            link.controller(), link.speed(), link.targetUids(), link.targetIncarnations());
                }
            } catch (NeedSelection n) {
                pendingSelect = n.request;
                return false;
            }
        }
        if (!fizzled && !effectNegated) destroyFragileTargets(link);
        events.add(new DuelEvent.ChainLinkResolved(link.number(), src.uid, fizzled));
        flushAdditions();
        if (isCardActivation && src.zone().isOnField() && src.isFaceUp() && !(src.data.isMonster() && src.zone() == ZoneType.MONSTER_ZONE)   // Piège copié par un monstre (Rafflesia)
                && (!staysOnField(src) || Integer.valueOf(src.incarnation()).equals(annulled.get(src.uid)))) {   // face verso : Malfunction
            moveCard(src, ZoneType.GRAVEYARD, -1);
        }
        Integer useDamage = linkDamage.remove(link.number());
        // EDOPro : EVENT_CHAIN_SOLVED, donc rien si l'activation a été annulée
        if (useDamage != null && !negatedLinks.contains(link.number())) borrowDamage(src, link.controller(), useDamage);
        return true;
    }

    /**
     * Archfiends : « when this card is targeted by the effect of a card controlled by your opponent, when resolving the effect,
     * roll a six-sided die. If the result is …, negate the effect and destroy the opponent's card. » Le dé est lancé par le
     * contrôleur de la carte protégée, une fois par maillon ; retourne vrai si l'effet est annulé.
     */
    private boolean diceProtects(ChainLink link, Ctx rctx) {
        for (int i = 0; i < link.targetUids().size(); i++) {
            CardInstance t = state.card(link.targetUids().get(i));
            boolean same = link.targetIncarnations().size() <= i || (t != null && t.incarnation() == link.targetIncarnations().get(i));
            if (t == null || !same || t.zone() != ZoneType.MONSTER_ZONE || !t.isFaceUp() || t.controller() == link.controller()) continue;
            int[] set = null;
            if (restricted(t, EffectParts.RestrictionKind.DICE_NEGATES_3)) set = new int[]{3};
            else if (restricted(t, EffectParts.RestrictionKind.DICE_NEGATES_2_5)) set = new int[]{2, 5};
            else if (restricted(t, EffectParts.RestrictionKind.DICE_NEGATES_1_3_6)) set = new int[]{1, 3, 6};
            if (set == null) continue;
            int die = rctx.rollDieFor(t.controller());
            for (int v : set) {
                if (v != die) continue;
                annulScale(link);
                events.add(new DuelEvent.ActivationNegated(link.number(), link.source().uid, resolving == null ? -1 : resolving.controller(),
                    link.effect().type() == EffectType.CARD_ACTIVATION ? link.controller() : -1));
                if (link.source().zone().isOnField()) new Ctx(t, t.controller(), List.of()).destroy(link.source());
                return true;
            }
            return false;
        }
        return false;
    }

    /** Warlock of the Ice Barrier : SPELLS_MUST_BE_SET porté par un monstre, tant que son filtre (testé sur lui) est vrai. */
    private boolean monsterSetRule() {
        if (!anyDeclares(EffectParts.RestrictionKind.SPELLS_MUST_BE_SET)) return false;
        for (CardInstance c : state.allCards()) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || !mayDeclare(c, EffectParts.RestrictionKind.SPELLS_MUST_BE_SET)) continue;
            for (EffectDefinition e : effectsOf(c))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.SPELLS_MUST_BE_SET
                        && !effectsNegated(c) && e.restriction().affected().test(new Ctx(c, c.controller(), List.of()), c)) return true;
        }
        return false;
    }

    /** Une carte face recto (non annulée) de l'adversaire annule tous les effets activés par le contrôleur de {@code link} (Cyber Blader). */
    private boolean opponentNegates(ChainLink link, EffectParts.RestrictionKind kind) {
        if (!anyDeclares(kind)) return false;
        for (CardInstance c : state.allCards()) {
            if (c.controller() == link.controller() || !c.zone().isOnField() || !c.isFaceUp()) continue;
            for (EffectDefinition e : effectsOf(c))
                if (e.restriction() != null && e.restriction().kind() == kind
                        && !effectsNegated(c) && e.restriction().affected().test(new Ctx(c, c.controller(), List.of()), c)) return true;
        }
        return false;
    }

    /** Goddess Bow : premier effet adverse de la Battle Phase annulé ; l'équipé peut alors attaquer une seconde fois. */
    private boolean negatedByEquipInBattle(ChainLink link, boolean negatable) {
        var kind = EffectParts.RestrictionKind.NEGATES_FIRST_OPPONENT_ACTIVATION_IN_BATTLE;
        if (!anyDeclares(kind)) return false;
        for (CardInstance c : List.copyOf(state.allCards())) {
            if (c.controller() == link.controller() || !c.zone().isOnField() || !c.isFaceUp() || !hasOwnRule(c, kind) || effectsNegated(c)
                    || softOptUsed.contains(c.uid + ":battle_negation")) continue;
            // « the first effect activated » : un maillon adverse plus ancien de la même Chaîne passe avant (résolution à rebours)
            if (state.chain().links().stream().anyMatch(l -> l.controller() == link.controller() && l.number() < link.number())) continue;
            Ctx own = new Ctx(c, c.controller(), List.of());
            CardInstance holder = own.equippedMonster(c);
            if (holder == null) continue;
            softOptUsed.add(c.uid + ":battle_negation");
            if (!negatable) continue;          // c'était pourtant « le premier effet » de cette Battle Phase
            int uid = holder.uid, life = holder.incarnation();
            own.restrictThisTurn(EffectParts.RestrictionKind.SECOND_ATTACK, (x, m) -> m.uid == uid && m.incarnation() == life);
            return true;
        }
        return false;
    }

    private boolean negatesTrapOnce(ChainLink link) {
        var kind = EffectParts.RestrictionKind.NEGATE_ONE_OPPONENT_TRAP_PER_TURN;
        for (CardInstance c : List.copyOf(state.allCards())) {
            if (c.controller() == link.controller() || !c.zone().isOnField() || !c.isFaceUp() || !mayDeclare(c, kind)
                    || softOptUsed.contains(c.uid + ":trap_talons")) continue;
            for (EffectDefinition e : effectsOf(c))
                if (e.restriction() != null && e.restriction().kind() == kind && !effectsNegated(c)
                        && e.restriction().affected().test(new Ctx(c, c.controller(), List.of()), c))
                    return softOptUsed.add(c.uid + ":trap_talons");
        }
        return false;
    }

    /** Spirit Reaper : détruit après la résolution d'un effet qui le ciblait face recto (sans chaîne). */
    private void destroyFragileTargets(ChainLink link) {
        for (int i = 0; i < link.targetUids().size(); i++) {
            CardInstance t = state.card(link.targetUids().get(i));
            if (t == null || t.incarnation() != link.targetIncarnations().get(i) || !t.zone().isOnField() || !t.isFaceUp()
                    || effectsNegated(t) || !hasOwnRule(t, EffectParts.RestrictionKind.DESTROYED_AFTER_TARGETED)) continue;
            new Ctx(t, t.controller(), List.of()).destroy(t);
        }
    }

    /** Gravekeeper's Chief : {@code player} contrôle déjà un autre exemplaire face recto de cette carte « unique ». */
    private final Map<Integer, int[]> arrivedThisTurn = new HashMap<>();   // uid → {incarnation, tour} (Invoquée ou Posée)

    private void noteArrival(int uid) {
        CardInstance c = state.card(uid);
        if (c != null) arrivedThisTurn.put(uid, new int[]{c.incarnation(), state.turnNumber()});
    }

    /** Gravekeeper's Chief : {@code player} a déjà un autre exemplaire face recto. */
    /** Une carte adverse de {@code player} interdit-elle de répondre à l'activation de {@code activated} ? */
    private boolean opponentMayNotRespond(int player, CardInstance activated) {
        EffectParts.RestrictionKind kind = EffectParts.RestrictionKind.OPPONENT_CANNOT_RESPOND_TO_THIS_ACTIVATION;
        if (!anyDeclares(kind)) return false;
        for (CardInstance src : state.player(DuelState.opponentOf(player)).monsters()) {
            if (!src.isFaceUp() || !mayDeclare(src, kind) || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == kind
                        && e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), activated)) return true;
        }
        return false;
    }

    private boolean uniqueCopyControlled(CardInstance c, int player) { return uniqueCopyControlled(c, player, consideredGone); }

    /** {@code leaving} : monstre Sacrifié par la procédure, qui ne compte plus. « 1 Kaiju » : par joueur. */
    private boolean uniqueCopyControlled(CardInstance c, int player, CardInstance leaving) {
        if (hasOwnRule(c, EffectParts.RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD_PER_PLAYER))
            return state.player(player).monsters().stream().anyMatch(m -> m != c && m != leaving && m.isFaceUp()
                    && ownRuleAllows(c, EffectParts.RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD_PER_PLAYER, m));
        if (hasOwnRule(c, EffectParts.RestrictionKind.UNIQUE_ON_FIELD))
            return state.monstersOnField().stream().anyMatch(m -> m != c && m.isFaceUp() && m.data.id() == c.data.id());
        if (hasOwnRule(c, EffectParts.RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD))
            return state.monstersOnField().stream().anyMatch(m -> m != c && m.isFaceUp()
                    && ownRuleAllows(c, EffectParts.RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD, m));
        if (!hasOwnRule(c, EffectParts.RestrictionKind.UNIQUE_FACE_UP)) return false;
        return java.util.stream.Stream.concat(state.player(player).monsters().stream(), state.player(player).spellTraps().stream())
                .anyMatch(m -> m != c && m.isFaceUp() && m.data.id() == c.data.id());
    }

    /** « Chaque joueur ne peut contrôler qu'1 … de monstre » : Type (Rivalry of Warlords) ou Attribut (Gozen Match). */
    private enum OnePerPlayer {
        TYPE(EffectParts.RestrictionKind.ONE_TYPE_PER_PLAYER, "ygocraft.select.rivalry_type"),
        ATTRIBUTE(EffectParts.RestrictionKind.ONE_ATTRIBUTE_PER_PLAYER, "ygocraft.select.gozen_attribute");

        final EffectParts.RestrictionKind rule;
        final String prompt;

        OnePerPlayer(EffectParts.RestrictionKind rule, String prompt) { this.rule = rule; this.prompt = prompt; }
    }

    private int kindOf(OnePerPlayer k, CardInstance c) {
        return k == OnePerPlayer.TYPE ? raceOf(c).ordinal() : attributeOf(c).ordinal();
    }

    /**
     * {@code player} contrôle un monstre face recto d'un autre Type / Attribut que {@code c} (vérifié avant les Sacrifices,
     * qui sont encore sur le Terrain).
     */
    private boolean warlordsForbid(CardInstance c, int player) {
        if (!c.data.isMonster()) return false;
        for (OnePerPlayer k : OnePerPlayer.values()) {
            if (!ruleActive(k.rule)) continue;
            int mine = kindOf(k, c);
            if (state.player(player).monsters().stream().anyMatch(m -> m != c && m.isFaceUp() && kindOf(k, m) != mine)) return true;
        }
        return false;
    }

    /**
     * Sans chaîne : chaque joueur ne garde que ses monstres face recto d'1 Type / Attribut ; les autres sont envoyés au
     * Cimetière (règle). S'il en a plusieurs et que celui gardé jusqu'ici n'en fait pas partie, il choisit (un monstre
     * dont il garde le Type / l'Attribut). Rien entre le début du Damage Step et le calcul des dommages.
     */
    private void enforceRivalry() {
        for (OnePerPlayer k : OnePerPlayer.values()) {
            int[] kept = keptKind[k.ordinal()];
            if (!ruleActive(k.rule)) { kept[0] = kept[1] = -1; continue; }
            DamageStepTiming t = state.damageTiming();
            if (t != null && t.ordinal() < DamageStepTiming.AFTER_CALCULATION.ordinal()) continue;
            for (int i = 0; i < 2; i++) {
                int p = i == 0 ? state.turnPlayer() : DuelState.opponentOf(state.turnPlayer());
                List<CardInstance> up = state.player(p).monsters().stream().filter(CardInstance::isFaceUp).toList();
                Set<Integer> kinds = new HashSet<>();
                for (CardInstance m : up) kinds.add(kindOf(k, m));
                if (kinds.isEmpty()) { kept[p] = -1; continue; }
                if (kinds.size() == 1) { keepOnly(k, p, kinds.iterator().next()); continue; }
                if (kinds.contains(kept[p])) { keepOnly(k, p, kept[p]); continue; }
                if (pendingSelect == null && resolving == null) {           // pas au milieu d'une résolution
                    pendingSelect = warlordQuestion = new PendingDecision.SelectCards(p, k.prompt,
                            up.stream().map(m -> m.uid).toList(), up.stream().map(m -> m.data.id()).toList(), 1, 1);
                    warlordQuestionRule = k;
                }
                return;
            }
        }
    }

    private void keepOnly(OnePerPlayer k, int player, int keep) {
        keptKind[k.ordinal()][player] = keep;
        for (CardInstance m : List.copyOf(state.player(player).monsters()))
            if (m.isFaceUp() && kindOf(k, m) != keep) moveCard(m, ZoneType.GRAVEYARD, -1);
    }

    /**
     * Remove Brainwashing, sans chaîne : tant qu'elle s'applique, chaque monstre revient à son propriétaire (sans zone
     * libre : envoyé au Cimetière) ; quand elle disparaît, il repart au joueur qui le contrôlait si l'effet de contrôle
     * s'applique encore (une fin de contrôle retire la reprise : {@link #controlEnded}).
     */
    private void enforceBrainwashing() {
        if (ruleActive(EffectParts.RestrictionKind.CONTROL_TO_OWNERS)) {
            if (brainwashQuestion != null) return;
            for (int i = 0; i < 2; i++) {                   // trop de monstres à rendre : le propriétaire choisit ceux envoyés (EDOPro)
                int p = i == 0 ? state.turnPlayer() : DuelState.opponentOf(state.turnPlayer());
                List<CardInstance> back = state.monstersOnField().stream().filter(m -> m.owner == p && m.controller() != p).toList();
                long leaving = state.player(p).monsters().stream().filter(m -> m.owner != p).count();
                int free = 0;
                for (int z = 0; z < PlayerState.MONSTER_ZONES; z++) if (state.player(p).monsterZoneUsable(z)) free++;
                int excess = (int) (back.size() - leaving - free);
                if (excess <= 0) continue;
                if (pendingSelect == null && resolving == null)
                    pendingSelect = brainwashQuestion = new PendingDecision.SelectCards(p, "ygocraft.select.brainwash_grave",
                            back.stream().map(m -> m.uid).toList(), back.stream().map(m -> m.data.id()).toList(), excess, excess);
                return;
            }
            List<CardInstance> stuck = new ArrayList<>(state.monstersOnField().stream().filter(m -> m.controller() != m.owner).toList());
            for (boolean moved = true; moved; ) {           // un monstre qui part libère une zone pour un autre
                moved = false;
                for (CardInstance m : List.copyOf(stuck)) {
                    int was = m.controller();
                    if (!state.switchControl(m, m.owner)) continue;
                    brainwashReturned(m, was);
                    stuck.remove(m);
                    moved = true;
                }
            }
            while (stuck.size() >= 2) {                     // Terrains pleins : les deux contrôles reviennent ensemble
                CardInstance a = stuck.removeFirst();
                CardInstance b = stuck.stream().filter(m -> m.controller() == a.owner).findFirst().orElse(null);
                if (b == null) { stuck.addLast(a); break; }
                stuck.remove(b);
                int wa = a.controller(), wb = b.controller();
                state.swapControl(a, b);
                brainwashReturned(a, wa);
                brainwashReturned(b, wb);
            }
            for (CardInstance m : stuck) moveCard(m, ZoneType.GRAVEYARD, -1);   // garde-fou : ne devrait plus arriver
            return;
        }
        for (Map.Entry<Integer, int[]> en : List.copyOf(brainwashClaims.entrySet())) {
            CardInstance m = state.card(en.getKey());
            int taker = en.getValue()[1];
            if (m != null && m.zone() == ZoneType.MONSTER_ZONE && m.incarnation() == en.getValue()[0] && m.controller() == m.owner
                    && !controlLocked(m) && state.switchControl(m, taker))
                events.add(new DuelEvent.ControlChanged(m.uid, m.owner, taker));
        }
        brainwashClaims.clear();
    }

    private void brainwashReturned(CardInstance m, int was) {
        brainwashClaims.put(m.uid, new int[]{m.incarnation(), was});
        events.add(new DuelEvent.ControlChanged(m.uid, was, m.owner));
    }

    /** Un effet de contrôle se termine (le monstre doit revenir à son propriétaire) : Remove Brainwashing ne le rendra plus. */
    private void controlEnded(CardInstance m) { brainwashClaims.remove(m.uid); }

    /** Necrovalley s'applique à cette carte du Cimetière (Gravekeeper's Chief protège le Cimetière de son contrôleur). */
    private boolean necrovalleyAppliesTo(CardInstance c) {
        if (!ruleActive(EffectParts.RestrictionKind.NECROVALLEY)) return false;
        for (CardInstance src : state.allCards())
            if (src.controller() == c.owner && src.zone().isOnField() && src.isFaceUp() && !effectsNegated(src)
                    && hasOwnRule(src, EffectParts.RestrictionKind.OWN_GRAVEYARD_UNAFFECTED_BY_NECROVALLEY)) return false;
        return true;
    }

    /** Magie Continue / d'Équipement / de Terrain ou Piège Continu : son effet n'existe que tant qu'elle est face recto. */
    private static boolean staysFaceUpType(CardInstance c) {
        if (c.data.isSpell()) return c.data.spellType() == SpellType.CONTINUOUS || c.data.spellType() == SpellType.EQUIP
                || c.data.spellType() == SpellType.FIELD;
        return c.data.isTrap() && c.data.trapType() == com.ygocraft.engine.card.TrapType.CONTINUOUS;
    }

    /** Propriété de la carte elle-même (où qu'elle soit) : « cannot be negated ». */
    private boolean cannotBeNegated(CardInstance c) {
        return hasOwnRule(c, EffectParts.RestrictionKind.CANNOT_BE_NEGATED) || negationProof(c)
                || c.zone().isOnField() && anyDeclares(EffectParts.RestrictionKind.ACTIVATIONS_AND_EFFECTS_CANNOT_BE_NEGATED)
                && restricted(c, EffectParts.RestrictionKind.ACTIVATIONS_AND_EFFECTS_CANNOT_BE_NEGATED)
                || c.data.isTrap() && c.data.trapType() == com.ygocraft.engine.card.TrapType.NORMAL
                && restricted(c, EffectParts.RestrictionKind.NORMAL_TRAPS_CANNOT_BE_NEGATED);
    }

    /** Traptrix : ce monstre ignore le Piège Normal « Hole » {@code by}. */
    private boolean ignoresHoleTrap(CardInstance by, CardInstance target) {
        return by != null && com.ygocraft.engine.effect.Filters.isHoleTrap(by.data)
                && restricted(target, EffectParts.RestrictionKind.UNAFFECTED_BY_HOLE_TRAPS);
    }

    /** « This activation and effect cannot be negated » : l'effet seul, par sa clé {@code sure_…}. */
    private static boolean unnegatable(ChainLink link) { return link.effect().key().startsWith("sure_"); }

    /** Activation impossible à annuler : la carte elle-même, ou un effet de monstre LUMIÈRE sous Constellar Belt. */
    private boolean activationUnnegatable(ChainLink link) {
        CardInstance c = link.source();
        return cannotBeNegated(c) || unnegatable(link) || c.data.isMonster() && link.effect().type() != EffectType.CARD_ACTIVATION
                && c.data.monster().attribute() == com.ygocraft.engine.card.Attribute.LIGHT
                && cardRestrictionActive(EffectParts.RestrictionKind.LIGHT_ACTIVATIONS_CANNOT_BE_NEGATED);
    }

    /** Vehicroid Connection Zone : les effets de ce monstre du Terrain ne peuvent pas être annulés. */
    private boolean negationProof(CardInstance c) {
        for (Object[] f : floatingRestrictions)
            if (f[1] == EffectParts.RestrictionKind.EFFECTS_CANNOT_BE_NEGATED && (int) f[0] >= state.turnNumber()
                    && ((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], (int) f[4], List.of()), c)) return true;
        return false;
    }

    /** La carte elle-même porte cette règle, où qu'elle soit. */
    /** Blindly Loyal Goblin : face recto sur le Terrain, son contrôle ne change pas. */
    private boolean controlLocked(CardInstance c) {
        return c.zone().isOnField() && c.isFaceUp() && (hasOwnRule(c, EffectParts.RestrictionKind.CONTROL_LOCKED)
                || materialRule(c, EffectParts.RestrictionKind.CONTROL_LOCKED));
    }

    /** Guardians : « Cannot be Summoned unless you control a face-up … » ({@code player} : celui qui l'Invoquerait). */
    public boolean summonConditionMet(CardInstance c, int player) {
        for (EffectDefinition e : effectsOf(c))
            if (e.restriction() != null && (e.restriction().kind() == EffectParts.RestrictionKind.SUMMON_REQUIRES
                    || e.restriction().kind() == EffectParts.RestrictionKind.NORMAL_OR_FLIP_SUMMON_REQUIRES)
                    && !e.restriction().affected().test(new Ctx(c, player, List.of()), c)) return false;
        return true;
    }

    /** Idem pour une Invocation Spéciale : les conditions « Normal ou Flip seulement » (Terrorking Archfiend) ne s'appliquent pas. */
    private boolean specialSummonConditionMet(CardInstance c, int player) {
        for (EffectDefinition e : effectsOf(c))
            if (e.restriction() != null && (e.restriction().kind() == EffectParts.RestrictionKind.SUMMON_REQUIRES
                    || e.restriction().kind() == EffectParts.RestrictionKind.SPECIAL_SUMMON_REQUIRES)
                    && !e.restriction().affected().test(new Ctx(c, player, List.of()), c)) return false;
        return true;
    }

    private boolean hasOwnRule(CardInstance c, EffectParts.RestrictionKind kind) {
        if (!mayDeclare(c, kind)) return false;
        for (EffectDefinition e : effectsOf(c)) if (e.restriction() != null && e.restriction().kind() == kind) return true;
        return false;
    }

    /** Genres de règles portés par au moins une carte du duel : un balayage pour un autre genre est inutile. */
    private final java.util.EnumSet<EffectParts.RestrictionKind> inDuel = java.util.EnumSet.noneOf(EffectParts.RestrictionKind.class);
    private int inDuelStamp = -1;

    private boolean anyDeclares(EffectParts.RestrictionKind kind) {
        if (!gainedEffects.isEmpty()) return true;
        if (inDuelStamp != state.uidStamp()) {
            inDuelStamp = state.uidStamp();
            inDuel.clear();
            for (CardInstance c : state.allCards()) inDuel.addAll(c.declared(scripts));
        }
        return inDuel.contains(kind);
    }

    /** Tri rapide avant {@link #effectsOf} : faux = aucun effet de cette carte ne peut porter la règle. */
    private boolean mayDeclare(CardInstance c, EffectParts.RestrictionKind kind) {
        return c.declared(scripts).contains(kind) || !gainedEffects.isEmpty() && gainedEffects.containsKey(c.uid);
    }

    private String select(int player, List<Integer> uids) {
        PendingDecision.SelectCards s = pendingSelect;
        if (s == null) return E_WRONG_PHASE;
        if (player != s.player()) return E_NO_PRIORITY;
        if (uids.size() < s.min() || uids.size() > s.max() || new HashSet<>(uids).size() != uids.size()
                || !s.candidates().containsAll(uids))
            return E_BAD_SELECTION;
        pendingSelect = null;
        if (s == brainwashQuestion) {                         // sans zone libre (Remove Brainwashing)
            brainwashQuestion = null;
            for (int uid : uids) moveCard(state.card(uid), ZoneType.GRAVEYARD, -1);
            enforceBrainwashing();                            // les autres reviennent
            return null;
        }
        if (s == laterQuestion) {                             // rejoué avec ses réponses par runLaterEffects, à la fin de submit
            laterQuestion = null;
            laterAnswers.add(List.copyOf(uids));
            return null;
        }
        if (s == warlordQuestion) {                           // Type gardé (Rivalry of Warlords)
            warlordQuestion = null;
            keepOnly(warlordQuestionRule, player, kindOf(warlordQuestionRule, state.card(uids.getFirst())));
            return null;
        }
        if (pendingPendulumGuard != null) {                   // Odd-Eyes Pendulum Dragon : « réduire à 0 ? »
            if (!uids.isEmpty()) {
                hardOptUsed.add((String) pendingPendulumGuard[0]);
                noBattleDamage[(int) pendingPendulumGuard[1]] = true;
            }
            pendingPendulumGuard = null;
            damageCalculation();
            return null;
        }
        if (pendingSpellVictim >= 0) {                        // Pumprincess détruite au combat
            if (uids.isEmpty()) spellDeclined.add(pendingSpellVictim);
            pendingSpellVictim = -1;
            damageCalculation();
            return null;
        }
        if (pendingDeckTopVictim >= 0) {
            deckTopChoice.put(pendingDeckTopVictim, !uids.isEmpty());
            pendingDeckTopVictim = -1;
            damageCalculation();
            return null;
        }
        if (pendingSecondUnit >= 0) {                         // second Matériel détaché à la place (combat)
            secondUnit.put(pendingSecondUnit, uids.getFirst());
            pendingSecondUnit = -1;
            damageCalculation();
            return null;
        }
        if (pendingGuard >= 0) {                              // carte du Cimetière bannie à la place (combat)
            guardChoice.put(pendingGuard, uids.isEmpty() ? -1 : uids.getFirst());
            pendingGuard = -1;
            damageCalculation();
            return null;
        }
        if (pendingUnionVictim >= 0) {                        // Union choisie pour protéger un monstre au combat
            unionChoice.put(pendingUnionVictim, uids.isEmpty() ? -1 : uids.getFirst());
            pendingUnionVictim = -1;
            damageCalculation();
            return null;
        }
        if (pendingForcedAttacker >= 0) {                     // cible de l'attaque obligatoire (Diffusion Wave-Motion)
            int atk = pendingForcedAttacker;
            pendingForcedAttacker = -1;
            return declareAttack(player, atk, uids.getFirst());
        }
        if (pendingAttackCost != null) {                      // monstre Sacrifié pour attaquer (Insect Queen)
            int[] pa = pendingAttackCost;
            pendingAttackCost = null;
            attackCostChoice = uids.getFirst();
            return declareAttack(pa[1], pa[0], pa[2]);
        }
        if (pendingPatrician != null) {                       // cible choisie par le joueur de Patrician of Darkness
            int[] pa = pendingPatrician;
            int target = uids.getFirst();
            if (pa[2] == 0) {                                 // étape 0 : attaque directe ? (Oui / Non)
                List<Integer> legal = patricianTargets(pa[1], state.card(pa[0]));
                if (target == 1 && legal.size() > 1) {
                    pa[2] = 1;
                    pendingSelect = patricianQuestion(pa[1], legal);
                    return null;
                }
                target = target == 0 ? Action.DeclareAttack.DIRECT : legal.getFirst();
            }
            String err = declareAttack(pa[1], pa[0], target);
            pendingPatrician = null;
            return err;
        }
        if (pendingDeckProcedure != -1) {                      // Familiar-Possessed depuis le Deck : le monstre, puis ses matériels
            int step = pendingDeckProcedure;
            pendingDeckProcedure = -1;
            if (uids.isEmpty()) return null;                  // il renonce
            if (step == CHOOSE_FAMILIAR) return askProcedurePair(player, state.card(uids.getFirst()));
            String err = handProcedure(player, state.card(step), uids);
            if (err != null) { pendingDeckProcedure = step; pendingSelect = s; return E_BAD_SELECTION; }
            return null;
        }
        if (pendingDetach != null) {                          // Number 21 : le Matériel choisi est détaché, puis le Xyz est posé
            Object[] o = pendingDetach;
            pendingDetach = null;
            CardInstance m = state.card((int) o[0]);
            new Ctx(m, player, List.of()).paying().detachMaterial(state.card(uids.getFirst()));
            placeXyz(player, m, List.of(state.card((int) o[1])), (int) o[2]);
            askProcedurePosition(player, m);
            return null;
        }
        if (pendingBanishProcedureUid >= 0) {                 // cartes bannies pour Invoquer ce monstre depuis la main
            CardInstance m = state.card(pendingBanishProcedureUid);
            var proc = summonProcedureOf(m.data);
            if (!procedureSelectionAllowed(m, player, proc, uids)) {
                pendingSelect = s;
                return E_BAD_SELECTION;
            }
            pendingBanishProcedureUid = -1;
            payHandTax(player, m, true);
            // Attributs communs à tout ce qui est banni, lus AVANT (un monstre du Terrain peut en avoir d'autres : Spirit Elimination)
            int sharedAttributes = 0;
            Ctx reading = new Ctx(m, player, List.of());
            for (var a : com.ygocraft.engine.card.Attribute.values())
                if (uids.stream().map(state::card).allMatch(c -> reading.hasAttribute(c, a))) sharedAttributes |= 1 << a.ordinal();
            int materialLevels = uids.stream().map(state::card).filter(c -> c.data.isMonster() && c.data.monster().hasLevel())
                    .mapToInt(c -> c.data.monster().level()).sum();
            List<int[]> gone = new ArrayList<>();
            for (int uid : uids) {
                CardInstance c = state.card(uid);
                int position = c.position() == null ? 0 : c.position().ordinal();
                if (hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_DISCARDS)) new Ctx(m, player, List.of()).paying().discard(c);
                else if (hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_DETACHES)) new Ctx(m, player, List.of()).paying().detachMaterial(c);
                else moveCard(c, proc.sends() ? ZoneType.GRAVEYARD : ZoneType.BANISHED, -1);
                gone.add(new int[]{uid, c.incarnation(), position});
            }
            procedureBanished.put(m.uid, gone);   // avant le placement : lu dès l'événement d'Invocation
            placeProcedureMonster(m, state.player(player).freeMonsterZone(), player, SummonType.SPECIAL);
            if (hasOwnRule(m, EffectParts.RestrictionKind.PROCEDURE_BANISHES_FROM_DECK)) state.shuffleDeck(player, rng);
            cardCounters.put(m.uid + ":" + BANISHED_KEY, new int[]{m.incarnation(), uids.size()});
            cardCounters.put(m.uid + ":material_levels", new int[]{m.incarnation(), materialLevels});
            cardCounters.put(m.uid + ":" + EffectContext.MATERIAL_ATTRIBUTES_COUNTER, new int[]{m.incarnation(), sharedAttributes});
            procedureSummons.put(m.uid, m.incarnation());
            askProcedurePosition(player, m);
            return null;
        }
        if (!pendulumArrivals.isEmpty()) {                    // Invocation Pendule : les monstres cochés vont en Défense
            for (int uid : uids) state.card(uid).setPosition(BattlePosition.FACE_UP_DEFENSE);
            openResponseWindow("summon:" + pendulumArrivals.getFirst());
            pendulumArrivals = List.of();
            List<DuelEvent> happened = new ArrayList<>(procedureSummonEvents);
            happened.addAll(recentEvents);
            recentEvents = List.copyOf(happened);
            procedureSummonEvents = List.of();
            return null;
        }
        if (pendingPositionUid >= 0) {                        // position choisie après une Invocation par procédure
            CardInstance m = state.card(pendingPositionUid);
            pendingPositionUid = -1;
            if (m != null && uids.getFirst() == 1 && m.zone() == ZoneType.MONSTER_ZONE) m.setPosition(BattlePosition.FACE_UP_DEFENSE);
            if (m != null) {
                openResponseWindow("summon:" + m.uid);
                List<DuelEvent> happened = new ArrayList<>(procedureSummonEvents);
                happened.addAll(recentEvents);
                recentEvents = List.copyOf(happened);
            }
            procedureSummonEvents = List.of();
            return null;
        }
        if (pendingAfterCost != null) {                       // cibles choisies après le coût (Spell Reproduction)
            Object[] pa = pendingAfterCost;
            CardInstance c = (CardInstance) pa[0];
            EffectDefinition e = (EffectDefinition) pa[1];
            List<CardInstance> chosen = uids.stream().map(state::card).toList();
            int activator = pa.length > 6 ? (int) pa[6] : player;                       // « chaque joueur choisit »
            Ctx after = new Ctx(c, activator, List.of());
            after.costValue = (int) pa[2];
            if (!e.targeting().now(after).setAllowed(after, chosen)) { pendingSelect = s; return E_BAD_SELECTION; }
            pendingAfterCost = null;
            if (pa.length > 6) {
                var all = (List<Integer>) pa[8];
                all.addAll(uids);
                if (askNextPlayer(c, e, after, pa)) return null;
                uids = all;
                chosen = uids.stream().map(state::card).toList();
            }
            pushLink(activator, c, e, List.copyOf(uids), chosen.stream().map(CardInstance::incarnation).toList(), (int) pa[2],
                    (int) pa[3], (boolean) pa[4], (List<DuelEvent>) pa[5]);
            return null;
        }
        if (pendingActivation != null) {                      // choix d'un coût / déclaration : on rejoue l'activation
            Object[] pa = pendingActivation;
            pendingActivation = null;
            activationAnswers.add(List.copyOf(uids));
            String err = activate((Integer) pa[0], (Action.Activate) pa[1]);
            if (err != null) activationAnswers.clear();
            return err;
        }
        if (pendingHook) {                                    // réponse à un effet d'avant-pioche sans chaîne (Maharaghi)
            pendingHook = false;
            hookAnswers.add(List.copyOf(uids));
            int drawer = state.turnPlayer();
            if (runPreDrawHooks(drawer) && !preDrawTriggers(drawer)) normalDraw();
            return null;
        }
        if (pendingMonsterTax != null) {                     // General Raiho of the Ice Barrier
            CardInstance taxer = pendingMonsterTax;
            pendingMonsterTax = null;
            if (uids.isEmpty()) negatedEffectLinks.add(resolving.number());
            else new Ctx(taxer, taxer.controller(), List.of()).discard(state.card(uids.getFirst()));
            continueResolving();
            return null;
        }
        if (pendingHandLook != null) {                       // Machina Fortress
            CardInstance looker = pendingHandLook;
            pendingHandLook = null;
            new Ctx(looker, s.player(), List.of()).discard(state.card(uids.getFirst()));
            continueResolving();
            return null;
        }
        answers.add(List.copyOf(uids));
        continueResolving();
        return null;
    }

    /**
     * Le joueur peut-il voir cette carte pendant un choix ? Ses propres zones privées (main, deck, Extra Deck), les zones
     * publiques et les cartes face recto : oui. Les cartes cachées de l'adversaire : non (affichées comme un dos de carte).
     */
    private boolean visibleTo(int player, CardInstance c) {
        if (c.zone().isPublic()) return true;
        if (c.zone().isOnField()) return c.isFaceUp() || c.controller() == player;
        return c.controller() == player;                       // = propriétaire, sauf carte prêtée
    }

    private int chainLinks;                                     // maillons de la chaîne en cours
    private final int[] extraNormal = new int[2], extraNormalTurn = {-1, -1};   // Chain Summoning
    private boolean chainRepeatedName;
    private final List<String> chainNames = new ArrayList<>();
    private int mainPhase1ChainTurn = -1;                       // dernier tour où une chaîne de 2+ a eu lieu en Main Phase 1
    private final Map<Integer, int[]> banishedBy = new HashMap<>();   // uid banni → {incarnation, joueur de l'effet}

    private boolean battleEndDue;

    private void finishChain() {
        if (battleEndDue) { battleEndDue = false; runPhaseHooks("battle_end"); }
        events.add(new DuelEvent.ChainResolved(chainLinks, chainRepeatedName));
        chainLinks = 0;
        chainRepeatedName = false;
        chainNames.clear();
        if (pendingAttack != null) answeredAttack = attackSerial;
        shieldedLinks.clear();
        negatedLinks.clear();
        negatedEffectLinks.clear();
        graveyardLinks.clear();
        handLinks.clear();
        lpCostLinks.clear();
        detachCostLinks.clear();
        oaths.clear();
        linkOrigins.clear();
        fieldMonsterLinks.clear();
        specialMonsterLinks.clear();
        trapShields.clear();
        damageRedirects.clear();
        damageToLpLinks.clear();
        swappedLinks.clear();
        damageAbsorbs.clear();
        damageNegations.clear();
        doubledDamageLinks.clear();
        drawDiscards.clear();
        graveLockVictims.clear();
        costValues.clear();
        declaredNameLinks.clear();
        recentEvents = List.copyOf(events);
        checkStateBased();
        if (state.isOver()) { responseWindow = null; flow = Flow.NONE; return; }
        // Neko Mane King : « It becomes the End Phase of this turn » — après les déclencheurs nés de cette chaîne (EDOPro)
        if (endMainNow) collectTriggers();
        if (endMainNow && pendingTriggers.stream().noneMatch(this::triggerPlaceable)) {
            endMainNow = false;
            if (state.phase() == Phase.MAIN1 || state.phase() == Phase.MAIN2) {
                closeResponseWindow();
                flow = Flow.NONE;
                nextPhase(state.turnPlayer());
                return;
            }
        }
        if (endPhaseNow) collectTriggers();
        if (endPhaseNow && pendingTriggers.stream().noneMatch(this::triggerPlaceable)) {
            endPhaseNow = false;
            if (state.phase() != Phase.END) {
                if (state.phase() == Phase.BATTLE) revertTempMods(EffectContext.Until.END_OF_BATTLE_PHASE);
                pendingAttack = null;
                pendingForcedAttacker = -1;
                endDamageStep();                                 // détruits au combat encore sur le Terrain
                state.setDamageTiming(null);
                flow = Flow.NONE;
                closeResponseWindow();
                endTurn();
                return;
            }
        }
        CardInstance summoned = summonedByEffect;
        summonedByEffect = null;
        if (summoned != null && summoned.zone() == ZoneType.MONSTER_ZONE) {        // comme une Invocation Normale : l'adversaire répond
            String before = responseWindow;
            responseWindow = (summoned.isFaceUp() ? "summon:" : "set:") + summoned.uid;
            windowPassesNeeded = flow == Flow.NONE ? 1 : 2;
            state.setPriority(DuelState.opponentOf(summoned.controller()));
            state.setConsecutivePasses(0);
            if (!activatable(state.priorityPlayer()).isEmpty()) return;
            responseWindow = before;
        }
        // chaîne résolue pendant une fenêtre de phase, de Damage Step ou d'attaque (Battle Step) : on reste dans la même
        // étape, le joueur du tour reprend la priorité (la fenêtre se rouvre si quelqu'un peut encore répondre)
        if (flow != Flow.NONE && responseWindow != null && (flow != Flow.ATTACK || pendingAttack != null && !forcedBattle)) {
            Flow f = flow;
            String w = f == Flow.ATTACK ? "attack:" + pendingAttack[0] : responseWindow;
            if (!openWindow(w, state.turnPlayer(), f)) continueFlow(f);
            else if (f == Flow.ATTACK && pendingTriggers.isEmpty()) giveAttackPriority(state.turnPlayer());
            return;
        }
        boolean open = flow == Flow.NONE && pendingAttack == null
                && (state.phase().isMain() || (state.phase() == Phase.BATTLE && state.battleStep() == BattleStep.BATTLE));
        closeResponseWindow();
        if (open && responseWindow == null && !state.isOver()) openAfterChainWindow();
    }

    /**
     * Après une chaîne, l'adversaire du joueur du tour peut répondre à ce qui vient de se passer (Invocation par un
     * effet, pioche, défausse…) avant que le joueur du tour ne refasse une action. Le joueur du tour, lui, peut déjà
     * activer ses cartes : il a la main. Fenêtre ouverte seulement si l'adversaire a de quoi répondre.
     */
    private void openAfterChainWindow() {
        responseWindow = "after_chain";
        windowPassesNeeded = 1;
        state.setPriority(DuelState.opponentOf(state.turnPlayer()));
        state.setConsecutivePasses(0);
        if (!activatable(DuelState.opponentOf(state.turnPlayer())).isEmpty()) return;
        responseWindow = null;
        state.setPriority(state.turnPlayer());
    }

    private boolean staysOnField(CardInstance c) {
        if (inPendulumZone(c) || lingering.containsKey(c.uid)) return true;
        if (c.data.isSpell()) {
            if (c.data.spellType() == SpellType.EQUIP) return equipBonus.containsKey(c.uid);
            return c.data.spellType().staysOnField();
        }
        // un Piège qui s'est équipé à un monstre (Blast with Chain) reste sur le Terrain
        return c.data.isTrap() && (c.data.trapType().staysOnField() || equipBonus.containsKey(c.uid));
    }

    /** Stellarknight Delteros : joueur qui ne peut rien activer jusqu'à la fin de la chaîne née de l'Invocation adverse (-1 = aucun). */
    private int summonSealed = -1;

    private void sealSummons(List<DuelEvent> happened) {
        if (!anyDeclares(EffectParts.RestrictionKind.OPPONENT_CANNOT_ACTIVATE_ON_OWN_SUMMON)) return;
        for (DuelEvent e : happened) {
            if (!(e instanceof DuelEvent.Summoned s) || s.type() == SummonType.FLIP) continue;
            for (CardInstance m : state.player(s.player()).monsters())
                if (m.isFaceUp() && !effectsNegated(m) && ownRuleAllows(m, EffectParts.RestrictionKind.OPPONENT_CANNOT_ACTIVATE_ON_OWN_SUMMON, m))
                    summonSealed = DuelState.opponentOf(s.player());
        }
    }

    /** Fenêtre de réponse à une action (invocation, attaque) : l'adversaire répond, un seul « passer » suffit. */
    private void openResponseWindow(String trigger) {
        recentEvents = List.copyOf(events);
        sealSummons(recentEvents);
        responseWindow = trigger;
        windowPassesNeeded = 1;
        state.setPriority(DuelState.opponentOf(state.turnPlayer()));
        state.setConsecutivePasses(0);
    }

    /**
     * Fenêtre de phase / de sous-étape (Draw, Standby, début et fin de Battle Phase, Damage Step, End Phase) :
     * {@code first} a la priorité, puis l'autre joueur ; les deux doivent passer. Comme dans Master Duel, elle
     * n'est ouverte QUE si au moins un joueur peut activer quelque chose (une fenêtre vide équivaut à deux « passer »).
     * @return true si la fenêtre est ouverte (le déroulement reprendra à {@code next} quand elle se fermera)
     */
    private boolean openWindow(String name, int first, Flow next) {
        recentEvents = List.copyOf(events);                 // « ce qui vient de se passer » = ce qui a mené à cette étape
        responseWindow = name;
        windowPassesNeeded = 2;
        flow = next;
        state.setConsecutivePasses(0);
        int second = DuelState.opponentOf(first);
        state.setPriority(second);
        boolean secondCan = !activatable(second).isEmpty();
        state.setPriority(first);
        collectTriggers();                                  // un changement de phase peut déclencher des effets (Standby, End…)
        if (!pendingTriggers.isEmpty()) return true;
        if (secondCan || !activatable(first).isEmpty()) {
            recentEvents = List.copyOf(events);
            return true;
        }
        responseWindow = null;
        windowPassesNeeded = 1;
        flow = Flow.NONE;
        state.setPriority(state.turnPlayer());
        return false;
    }

    private void closeResponseWindow() {
        responseWindow = null;
        windowPassesNeeded = 1;
        state.setPriority(state.turnPlayer());
        state.setConsecutivePasses(0);
        Flow f = flow;
        flow = Flow.NONE;
        if (!state.isOver()) continueFlow(f);
    }

    /** Reprend le déroulement du tour là où la fenêtre l'avait suspendu. */
    private void continueFlow(Flow f) {
        flow = Flow.NONE;
        switch (f) {
            case NONE -> {}
            case PRE_DRAW -> normalDraw();
            case DRAW -> enterStandbyPhase();
            case STANDBY -> enterMainPhase1();
            case BATTLE_START -> {
                setPhase(Phase.BATTLE, BattleStep.BATTLE);
                int[] a = queuedAttack;
                queuedAttack = null;
                if (a != null && a[0] == state.turnNumber()) declareAttack(state.turnPlayer(), a[1], a[2]);   // refusée si devenue illégale
            }
            case ATTACK -> startDamageStep();
            case DAMAGE_START -> beforeDamageCalculation();
            case DAMAGE_CALC -> damageCalculation();
            case DAMAGE_DESTROY -> endDamageStep();
            case DAMAGE_END -> leaveDamageStep();
            case BATTLE_END -> leaveBattlePhase();
            case END_PHASE -> finishEndPhase();
        }
    }

    // ---------------------------------------------------------------- combat

    private final int[][] firstAttacker = new int[2][];   // {tour, uid, incarnation} du premier attaquant du tour, par joueur
    private int[] queuedAttack;   // {tour, attaquant, cible} : glissé en Main Phase 1, déclarée à l'entrée en Battle Phase

    private String declareAttack(int player, int attackerUid, int targetUid) {
        if (player != state.turnPlayer()) return E_NOT_YOUR_TURN;
        if (state.phase() == Phase.MAIN1) {
            // jamais nextPhase() si la Battle Phase est interdite : il terminerait le tour
            CardInstance m = state.card(attackerUid);
            if (state.turnNumber() == 1 || noBattlePhaseTurn == state.turnNumber() || battlePhaseBarred()
                    || skippedPhases.contains(player + ":" + Phase.BATTLE)) return E_WRONG_PHASE;
            if (m == null || m.zone() != ZoneType.MONSTER_ZONE || m.controller() != player || !inAttackingPosition(m)
                    || m.attacksThisTurn() >= attacksAllowed(m)) return E_CANNOT_ATTACK;
            String illegal = attackError(player, m, targetUid);
            if (illegal != null) return illegal;
            String error = nextPhase(player);
            if (error != null) return error;
            if (state.phase() != Phase.BATTLE) return null;
            if (state.battleStep() != BattleStep.BATTLE) { queuedAttack = new int[]{state.turnNumber(), attackerUid, targetUid}; return null; }
        }
        if (state.phase() != Phase.BATTLE || state.battleStep() != BattleStep.BATTLE) return E_WRONG_PHASE;
        if (!state.chain().isEmpty() || responseWindow != null || pendingAttack != null) return E_CHAIN_OPEN;
        CardInstance atk = state.card(attackerUid);
        boolean replay = atk != null && atk.uid == replayAttacker;      // rejeu : l'attaque est déjà comptée
        if (atk == null || atk.zone() != ZoneType.MONSTER_ZONE || atk.controller() != player
                || !inAttackingPosition(atk) || (atk.attacksThisTurn() >= attacksAllowed(atk) && !replay))
            return E_CANNOT_ATTACK;
        String illegal = attackError(player, atk, targetUid);
        if (illegal != null) return illegal;
        List<CardInstance> oppMonsters = state.player(DuelState.opponentOf(player)).monsters();
        List<Object[]> taxes = attackTaxes(atk);                             // Toll, Gravekeeper's Servant…
        List<CardInstance> costChoices = replay ? List.of() : attackCostChoices(atk, player);
        if (costChoices.size() > 1 && costChoices.stream().noneMatch(c -> c.uid == attackCostChoice)) {   // Insect Queen
            pendingAttackCost = new int[]{attackerUid, player, targetUid};
            String prompt = effectsOf(atk).stream().filter(ef -> ef.attackCost() != null).findFirst().orElseThrow().attackCost().prompt();
            pendingSelect = new PendingDecision.SelectCards(player, prompt, costChoices.stream().map(c -> c.uid).toList(),
                    costChoices.stream().map(c -> c.data.id()).toList(), 1, 1);
            return null;
        }
        // Patrician of Darkness : l'adversaire choisit la cible parmi les monstres attaquables, et d'abord s'il y a une
        // attaque directe quand elle est possible (EDOPro : SelectEffectYesNo de l'adversaire) ; avant tout paiement
        if (!replay && pendingPatrician == null) {
            int defender = DuelState.opponentOf(player);
            List<Integer> legal = patricianTargets(player, atk);
            boolean direct = !legal.isEmpty() && attackError(player, atk, Action.DeclareAttack.DIRECT) == null;
            if (legal.size() + (direct ? 1 : 0) > 1 && choosesAttackTargets(defender)) {
                pendingPatrician = new int[]{attackerUid, player, direct ? 0 : 1};
                pendingSelect = direct ? PendingDecision.SelectCards.option(defender, "ygocraft.select.patrician_direct",
                        List.of("ygocraft.option.yes", "ygocraft.option.no")) : patricianQuestion(player, legal);
                return null;
            }
        }
        if (!replay) {
            atk.markAttacked();
            if (firstAttacker[player] == null || firstAttacker[player][0] != state.turnNumber())
                firstAttacker[player] = new int[]{state.turnNumber(), atk.uid, atk.incarnation()};
            battleAttackers.add(atk.uid);
            attackedOnTurn.put(atk.uid, state.turnNumber());
            if (targetUid == Action.DeclareAttack.DIRECT) directDeclarations.add(new int[]{atk.uid, atk.incarnation()});
            lastAttackTurn[player] = state.turnNumber();
            if (targetUid != Action.DeclareAttack.DIRECT) attackedTargets.computeIfAbsent(atk.uid, k -> new HashSet<>()).add(targetUid);
            for (EffectDefinition ef : effectsOf(atk))
                if (ef.attackCost() != null) ef.attackCost().pay().accept(new Ctx(atk, player, costChoices.size() < 2 ? costChoices
                        : List.of(state.card(attackCostChoice))).paying());
            attackCostChoice = -1;
            for (Object[] t : taxes) ((EffectParts.AttackTax) t[1]).pay().accept(new Ctx((CardInstance) t[0], player, List.of()).paying());
        }
        if (replay && reflectAttack == attackSerial) reflectAttack++;    // attaque rejouée : Dimension Wall s'applique encore
        replayAttacker = -1;
        if (chainAttacker >= 0 && chainAttacker != attackerUid) {       // « in a row » : un autre a attaqué, c'est perdu
            extraAttacks.remove(chainAttacker);
            attackOnly.remove(chainAttacker);
        }
        chainAttacker = -1;
        events.add(new DuelEvent.AttackDeclared(attackerUid, targetUid));
        pendingAttack = new int[]{attackerUid, targetUid, oppMonsters.size()};
        negatedAttacker = null;
        attackSerial++;
        forcedBattle = false;
        CardInstance negator = replay ? null : attackNegatedByRule(atk);                                  // Cyber Barrier Dragon
        if (negator != null) new Ctx(negator, negator.controller(), List.of()).negateAttack();
        else if (nextAttackNegatedBy != null && nextAttackNegatedOn == state.turnNumber()) {      // Hero Barrier
            CardInstance barrier = nextAttackNegatedBy;
            nextAttackNegatedBy = null;
            new Ctx(barrier, DuelState.opponentOf(player), List.of()).negateAttack();
        }
        flow = Flow.ATTACK;
        openResponseWindow("attack:" + attackerUid);
        giveAttackPriority(player);
        return null;
    }

    /** Fenêtre d'attaque : le joueur du tour d'abord s'il peut répondre (puis l'adversaire), sinon l'adversaire seul. */
    private void giveAttackPriority(int turn) {
        state.setPriority(turn);
        if (activatable(turn).isEmpty()) {
            state.setPriority(DuelState.opponentOf(turn));
            windowPassesNeeded = 1;
        } else windowPassesNeeded = 2;
    }

    private int[] pendingAttackCost;                                        // {attaquant, joueur, cible} : carte du coût d'attaque demandée
    private int attackCostChoice = -1;                                      // … son uid, jusqu'au paiement

    /** Cartes entre lesquelles choisir pour payer l'attaque de {@code atk} (vide : coût sans choix, ou aucun coût). */
    private List<CardInstance> attackCostChoices(CardInstance atk, int player) {
        for (EffectDefinition ef : effectsOf(atk))
            if (ef.attackCost() != null && ef.attackCost().choices() != null) return ef.attackCost().choices().apply(new Ctx(atk, player, List.of()));
        return List.of();
    }

    private CardInstance nextAttackNegatedBy;                               // Hero Barrier : la prochaine attaque de ce tour est annulée
    private int nextAttackNegatedOn = -1;

    /** En Attaque ou, pour Rampart Blaster et Total Defense Shogun, en Défense face recto. */
    private boolean inAttackingPosition(CardInstance c) {
        return c.position() == BattlePosition.FACE_UP_ATTACK || c.position() == BattlePosition.FACE_UP_DEFENSE
                && restricted(c, EffectParts.RestrictionKind.CAN_ATTACK_IN_DEFENSE);
    }

    /** La carte adverse qui annule cette attaque sans chaîne (NEGATES_NEXT_ATTACK, une fois par tour et par carte), ou null. */
    private CardInstance attackNegatedByRule(CardInstance atk) {
        for (CardInstance src : state.player(DuelState.opponentOf(atk.controller())).monsters()) {
            if (!src.isFaceUp() || softOptUsed.contains(src.uid + ":next_attack") || !hasOwnRule(src, EffectParts.RestrictionKind.NEGATES_NEXT_ATTACK)
                    || effectsNegated(src)) continue;
            Ctx ctx = new Ctx(src, src.controller(), List.of());
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.NEGATES_NEXT_ATTACK
                        && e.restriction().affected().test(ctx, src) && !ctx.shielded(atk)) {
                    softOptUsed.add(src.uid + ":next_attack");
                    return src;
                }
        }
        return null;
    }

    private boolean isToon(CardInstance c) {
        return c.data.isMonster() && (c.data.monster().has(com.ygocraft.engine.card.MonsterAbility.TOON)
                || restricted(c, EffectParts.RestrictionKind.TOON) || restricted(c, EffectParts.RestrictionKind.TREATED_AS_TOON));
    }

    /** Toon Kingdom du joueur {@code p} qui peut protéger {@code m}, ou null. */
    private CardInstance deckBanishGuard(CardInstance m) {
        var kind = EffectParts.RestrictionKind.MAY_BANISH_DECK_TOP_INSTEAD;
        int p = m.controller();
        if (m.zone() != ZoneType.MONSTER_ZONE || !m.isFaceUp() || state.player(p).deck().isEmpty() || banishForbidden(p)) return null;
        for (CardInstance guard : state.player(p).spellTraps()) {
            if (!guard.isFaceUp() || effectsNegated(guard)) continue;
            for (EffectDefinition e : effectsOf(guard))
                if (e.restriction() != null && e.restriction().kind() == kind
                        && e.restriction().affected().test(new Ctx(guard, p, List.of()), m)) return guard;
        }
        return null;
    }

    private void banishDeckTop(CardInstance guard, int p) {
        new Ctx(guard, p, List.of()).banishFaceDown(state.player(p).deck().getFirst());
    }

    /** Cet attaquant (en état d'attaquer) peut-il viser cette cible ? Ne modifie rien. @return l'erreur, ou null si légal */
    private String attackError(int player, CardInstance atk, int targetUid) {
        List<CardInstance> oppMonsters = state.player(DuelState.opponentOf(player)).monsters();
        if (restricted(atk, EffectParts.RestrictionKind.TOON)) {              // règles d'attaque des Toons
            List<CardInstance> oppToons = oppMonsters.stream()
                    .filter(m -> m.isFaceUp() && isToon(m)).toList();
            if (!oppToons.isEmpty() && oppToons.stream().noneMatch(m -> m.uid == targetUid)) return E_CANNOT_ATTACK;
        }
        // monstres qui ne peuvent pas être choisis comme cible d'une attaque (ex. The Legendary Fisherman avec Umi) : si
        // ce sont les seuls, l'attaque directe reste possible
        List<CardInstance> attackable = oppMonsters.stream()
                .filter(m -> !restricted(m, EffectParts.RestrictionKind.CANNOT_BE_ATTACKED)).toList();
        if (restricted(atk, EffectParts.RestrictionKind.ONLY_ATTACKS_FACE_DOWN)
                && oppMonsters.stream().noneMatch(m -> m.uid == targetUid && !m.isFaceUp())) return E_CANNOT_ATTACK;
        if (targetUid != Action.DeclareAttack.DIRECT && hasOwnRule(atk, EffectParts.RestrictionKind.ONLY_ATTACKS_MATCHING) && !effectsNegated(atk)
                && !ownRuleAllows(atk, EffectParts.RestrictionKind.ONLY_ATTACKS_MATCHING, state.card(targetUid))) return E_CANNOT_ATTACK;
        if (targetUid == Action.DeclareAttack.DIRECT) {
            boolean toonDirect = restricted(atk, EffectParts.RestrictionKind.TOON);   // déjà vérifié : aucun Toon adverse
            if (!attackable.isEmpty() && !toonDirect && !restricted(atk, EffectParts.RestrictionKind.CAN_ATTACK_DIRECTLY)) return E_CANNOT_ATTACK;
        } else if (attackable.stream().noneMatch(m -> m.uid == targetUid)
                || restricted(state.card(targetUid), EffectParts.RestrictionKind.CANNOT_BE_ATTACK_TARGET)    // A Feint Plan
                || guardedAgainst(targetUid, atk)) {
            return E_CANNOT_ATTACK;
        }
        int[] lone = firstAttacker[player];                                     // Divine Wind : 1 seul attaquant par Battle Phase
        if (lone != null && lone[0] == state.turnNumber() && (lone[1] != atk.uid || lone[2] != atk.incarnation())
                && oppMonsters.stream().anyMatch(m -> m.isFaceUp() && hasOwnRule(m, EffectParts.RestrictionKind.OPPONENT_ONE_ATTACKER)
                && !effectsNegated(m))) return E_CANNOT_ATTACK;
        int[] only = attackOnly.get(atk.uid);                                   // Great Poseidon Beetle
        if (only != null && only[0] == atk.incarnation() && only[1] == state.turnNumber() && only[2] != targetUid) return E_CANNOT_ATTACK;
        if (targetUid != Action.DeclareAttack.DIRECT && restricted(atk, EffectParts.RestrictionKind.ONLY_ATTACKS_HIGHEST_ATK)) {
            var top = oppMonsters.stream().filter(CardInstance::isFaceUp).mapToInt(this::effectiveAtk).max();
            if (top.isPresent() && oppMonsters.stream().noneMatch(m -> m.uid == targetUid && m.isFaceUp() && effectiveAtk(m) == top.getAsInt()))
                return E_CANNOT_ATTACK;
        }
        if (restricted(atk, EffectParts.RestrictionKind.CANNOT_ATTACK)) return E_CANNOT_ATTACK;
        if (restricted(atk, EffectParts.RestrictionKind.ATTACKS_ALL_MONSTERS) && atk.attacksThisTurn() > 0
                && (targetUid == Action.DeclareAttack.DIRECT || attackedTargets.getOrDefault(atk.uid, Set.of()).contains(targetUid)))
            return E_CANNOT_ATTACK;                                       // Asura Priest : pas deux fois le même monstre
        if (restricted(atk, EffectParts.RestrictionKind.ATTACKS_ALL_LIGHT_MONSTERS) && atk.attacksThisTurn() > 0 && atk.uid != replayAttacker
                && (!attackedTargets.containsKey(atk.uid) || attackedTargets.get(atk.uid).contains(targetUid)
                || oppMonsters.stream().noneMatch(m -> m.uid == targetUid && isLightTarget(m))))
            return E_CANNOT_ATTACK;                                       // Thousand Arms : ensuite, d'autres LUMIÈRE face recto seulement
        if (restricted(atk, EffectParts.RestrictionKind.ATTACKS_ALL_SPECIAL_SUMMONED) && atk.attacksThisTurn() > 0 && atk.uid != replayAttacker
                && (!attackedTargets.containsKey(atk.uid) || attackedTargets.get(atk.uid).contains(targetUid)
                || attackedTargets.get(atk.uid).stream().anyMatch(u -> !wasSpecial(u))
                || oppMonsters.stream().noneMatch(m -> m.uid == targetUid && specialSummoned(m))))
            return E_CANNOT_ATTACK;
        if (targetUid == Action.DeclareAttack.DIRECT && restricted(atk, EffectParts.RestrictionKind.CANNOT_ATTACK_DIRECTLY)) return E_CANNOT_ATTACK;
        if (targetUid == Action.DeclareAttack.DIRECT && atk.attacksThisTurn() > 0 && atk.uid != replayAttacker
                && restricted(atk, EffectParts.RestrictionKind.ATTACKS_MONSTERS_PER_FUSION_MATERIAL)) return E_CANNOT_ATTACK;   // seulement les monstres
        if (targetUid == Action.DeclareAttack.DIRECT && atk.attacksThisTurn() > 0 && atk.uid != replayAttacker
                && (restricted(atk, EffectParts.RestrictionKind.TWO_ATTACKS_ON_MONSTERS) || restricted(atk, EffectParts.RestrictionKind.THREE_ATTACKS_ON_MONSTERS))
                && !restricted(atk, EffectParts.RestrictionKind.SECOND_ATTACK) && !restricted(atk, EffectParts.RestrictionKind.THIRD_ATTACK))
            return E_CANNOT_ATTACK;
        for (EffectDefinition ef : effectsOf(atk)) {          // coût d'attaque (ex. Dark Elf : 1000 LP)
            if (ef.attackCost() == null) continue;
            if (!ef.attackCost().canPay().test(new Ctx(atk, player, List.of()))) return E_CANNOT_ATTACK;
        }
        int[] ban = attackBans.get(atk.uid);
        if (ban != null && ban[0] == atk.incarnation() && state.turnNumber() <= ban[1]) return E_CANNOT_ATTACK;
        List<CardInstance> mustTarget = oppMonsters.stream()
                .filter(m -> restricted(m, EffectParts.RestrictionKind.MUST_BE_ATTACKED)).toList();
        if (!mustTarget.isEmpty() && mustTarget.stream().noneMatch(m -> m.uid == targetUid)) return E_CANNOT_ATTACK;
        if (restricted(atk, EffectParts.RestrictionKind.LURED)) {                              // Terra Firma Gravity
            List<CardInstance> lures = attackable.stream().filter(m -> restricted(m, EffectParts.RestrictionKind.LURE)).toList();
            if (!lures.isEmpty() && lures.stream().noneMatch(m -> m.uid == targetUid)) return E_CANNOT_ATTACK;
        }
        for (Object[] t : attackTaxes(atk))
            if (!((EffectParts.AttackTax) t[1]).canPay().test(new Ctx((CardInstance) t[0], player, List.of()))) return E_CANNOT_ATTACK;
        return null;
    }

    /** En Défense, ce monstre peut attaquer maintenant un monstre adverse (Total Defense Shogun ; bouton de l'UI). */
    private boolean canAttackMonstersInDefense(CardInstance c) {
        return state.phase() == Phase.BATTLE && state.battleStep() == BattleStep.BATTLE && pendingAttack == null
                && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == state.turnPlayer() && c.position().isDefense() && inAttackingPosition(c)
                && (c.attacksThisTurn() < attacksAllowed(c) || c.uid == replayAttacker)
                && state.player(DuelState.opponentOf(c.controller())).monsters().stream().anyMatch(m -> attackError(c.controller(), c, m.uid) == null);
    }

    /** L'adversaire a des monstres, mais ce monstre peut quand même attaquer directement maintenant (bouton de l'UI). */
    private boolean canDeclareDirectAttack(CardInstance c) {
        int player = state.turnPlayer();
        return state.phase() == Phase.BATTLE && state.battleStep() == BattleStep.BATTLE && pendingAttack == null
                && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == player && inAttackingPosition(c)
                && (c.attacksThisTurn() < attacksAllowed(c) || c.uid == replayAttacker)
                && (c.position().isDefense() || !state.player(DuelState.opponentOf(player)).monsters().isEmpty())   // Rampart Blaster en Défense
                && attackError(player, c, Action.DeclareAttack.DIRECT) == null;
    }

    /** Monstre qui peut redéclarer son attaque après un rejeu (-1 = aucun) : pour l'UI et les tests. */
    public int replayAttacker() { return replayAttacker; }

    private boolean forcedBattle;                                        // Super Junior Confrontation : ni rejeu, ni autre attaque ensuite
    private int sealedAttack = -1;                                       // Confusion Chaff : n° de l'attaque sans activation possible

    /** Retour à l'Étape de Combat (fin d'une attaque, avec ou sans calcul des dommages). */
    /** Sauf si un effet a déjà mis fin à la Battle Phase pendant la fin de la Damage Step. */
    private final List<Object[]> damageStepMarks = new ArrayList<>();   // {carte, compteur} remis à 0 en fin de Damage Step

    private void leaveDamageStep() {
        if (state.battleStep() == BattleStep.DAMAGE) backToBattleStep();
    }

    private void backToBattleStep() {
        battleSurvivors.clear();
        if (pendingAttack != null && state.battleStep() == BattleStep.DAMAGE) {      // Spear Dragon : fin du Damage Step
            CardInstance a = state.card(pendingAttack[0]);
            if (a != null && a.zone() == ZoneType.MONSTER_ZONE && a.position() == BattlePosition.FACE_UP_ATTACK
                    && restricted(a, EffectParts.RestrictionKind.DEFENSE_AFTER_ATTACKING)) {
                a.setPosition(BattlePosition.FACE_UP_DEFENSE);
                events.add(new DuelEvent.PositionChanged(a.uid, BattlePosition.FACE_UP_DEFENSE, BattlePosition.FACE_UP_ATTACK));
            }
        }
        recordAttackEnd();
        for (Object[] o : guardPenalties)
            if (o[0] instanceof CardInstance g && g.zone() == ZoneType.MONSTER_ZONE)
                new Ctx(g, g.controller(), List.of()).modifyStats(g, -(int) o[1], -(int) o[1]);
        guardPenalties.clear();
        noBattleDamage[0] = false;
        noBattleDamage[1] = false;
        java.util.Arrays.fill(halvedBattleDamage, false);
        revertTempMods(EffectContext.Until.END_OF_DAMAGE_CALCULATION);      // combat annulé avant le calcul
        revertTempMods(EffectContext.Until.END_OF_DAMAGE_STEP);
        damageStepMarks.forEach((mark) -> new Ctx((CardInstance) mark[0], ((CardInstance) mark[0]).controller(), List.of())
                .setCardCounter((CardInstance) mark[0], (String) mark[1], 0));
        damageStepMarks.clear();
        damageStepFinals.forEach((uid, f) -> finalAtk.remove(uid, f));
        damageStepFinals.clear();
        damageStepDefFinals.forEach((uid, f) -> finalDef.remove(uid, f));
        damageStepDefFinals.clear();
        if (pendingAttack != null) for (Object[] m : List.copyOf(tempMods)) {          // Gauntlet Warrior : ce monstre a combattu
            CardInstance c = (CardInstance) m[0];
            if (m[4] != EffectContext.Until.END_OF_NEXT_BATTLE || c.uid != pendingAttack[0] && c.uid != pendingAttack[1]) continue;
            tempMods.remove(m);
            if (c.zone() == ZoneType.MONSTER_ZONE && c.incarnation() == (Integer) m[1]) c.addStatModifier(-(Integer) m[2], -(Integer) m[3]);
        }
        // Armades : ses interdictions durent jusqu'à la fin de la Damage Step, déclencheurs des monstres détruits compris
        if (pendingAttack != null && (damageStepMuted >= 0 || anyDeclares(EffectParts.RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED))) collectTriggers();
        endDamageStepLocks();
        pendingAttack = null;
        punch = null;
        graveLockVictims.clear();
        if (graveLockAttack != null && graveLockAttack[1] == attackSerial)      // Dododo Warrior : les détruits de ce combat
            for (int uid : lastBattle) {                                        // déclenchent ici après la Damage Step
                CardInstance v = state.card(uid);
                if (v != null && v.zone() == ZoneType.GRAVEYARD && v.controller() != graveLockAttack[0]) graveLockVictims.add(uid);
            }
        state.setDamageTiming(null);
        state.setBattleStep(BattleStep.BATTLE);
        events.add(new DuelEvent.PhaseChanged(Phase.BATTLE, BattleStep.BATTLE, null));
        checkStateBased();
        if (forcedBattle && !state.isOver()) {
            setPhase(Phase.BATTLE, BattleStep.END);
            if (ruleActive(EffectParts.RestrictionKind.NO_MAIN_PHASE_2)) endTurn();
            else setPhase(Phase.MAIN2, null);
        }
        forcedBattle = false;
    }

    /**
     * Fin de la fenêtre de réponse à l'attaque. Rejeu : si le nombre de monstres de l'adversaire a changé
     * (cible détruite, monstre invoqué…), l'attaque n'a pas lieu et l'attaquant peut redéclarer une attaque
     * (sur une autre cible, ou directe s'il n'y a plus de monstre) — ou ne pas attaquer.
     */
    private void startDamageStep() {
        if (pendingAttack == null) {                                     // attaque annulée (Magic Cylinder)
            boolean negated = events.stream().anyMatch(e -> e instanceof DuelEvent.AttackNegated);
            backToBattleStep();
            // « When a monster's attack is negated » : l'adversaire peut répondre à l'annulation (Counterforce)
            if (negated && responseWindow == null && !state.isOver()) openAfterChainWindow();
            return;
        }
        int attackerUid = pendingAttack[0], targetUid = pendingAttack[1], oppCount = pendingAttack[2];
        CardInstance atk = state.card(attackerUid);
        if (atk == null || atk.zone() != ZoneType.MONSTER_ZONE || atk.controller() != state.turnPlayer() && mirroredAttack != attackSerial
                || !inAttackingPosition(atk)) {
            backToBattleStep();                                          // l'attaquant n'est plus là (null : renvoyé dans le Deck) : plus d'attaque
            return;
        }
        int now = state.player(DuelState.opponentOf(atk.controller())).monsters().size();
        CardInstance def = targetUid == Action.DeclareAttack.DIRECT ? null : state.card(targetUid);
        boolean targetGone = targetUid != Action.DeclareAttack.DIRECT
                && (def == null || def.zone() != ZoneType.MONSTER_ZONE || def.controller() == atk.controller() && sealedAttack != attackSerial);
        if (targetGone && forcedBattle) { backToBattleStep(); return; }
        if (now != oppCount && !forcedBattle || targetGone) {
            replayAttacker = attackerUid;
            events.add(new DuelEvent.AttackReplay(attackerUid));
            backToBattleStep();
            return;
        }
        state.setBattleStep(BattleStep.DAMAGE);
        setTiming(DamageStepTiming.START);
        for (Object[] h : List.copyOf(phaseHooks))                        // à chaque Damage Step du tour (Super Rush Headlong)
            if ("damage_start".equals(h[1]) && (int) h[0] == state.turnNumber())
                asEffectOf((int) h[3], () -> ((EffectParts.Resolution) h[4]).resolve(new Ctx((CardInstance) h[2], (int) h[3], List.of())));
        if (!forcedBattle && sealedAttack != attackSerial && straightAttack != attackSerial && openWindow("damage_start", state.turnPlayer(), Flow.DAMAGE_START)) return;
        beforeDamageCalculation();
    }

    /** Avant le calcul : un monstre Verso DEF attaqué est retourné, puis fenêtre « avant / pendant le calcul ». */
    private void beforeDamageCalculation() {
        if (pendingAttack == null) { backToBattleStep(); return; }   // attaque annulée pendant la Damage Step (Cyber Ogre)
        CardInstance atk = state.card(pendingAttack[0]);
        CardInstance def = pendingAttack[1] == Action.DeclareAttack.DIRECT ? null : state.card(pendingAttack[1]);
        // null : un Jeton détruit (pendant la fenêtre) n'existe plus
        if (atk == null || atk.zone() != ZoneType.MONSTER_ZONE || (def == null && pendingAttack[1] != Action.DeclareAttack.DIRECT)
                || (def != null && def.zone() != ZoneType.MONSTER_ZONE)) {
            backToBattleStep();                                          // un monstre a quitté le terrain : pas de calcul
            return;
        }
        setTiming(DamageStepTiming.BEFORE_CALCULATION);
        if (def != null && def.position() == BattlePosition.FACE_DOWN_DEFENSE) {
            def.setPosition(BattlePosition.FACE_UP_DEFENSE);
            events.add(new DuelEvent.PositionChanged(def.uid, BattlePosition.FACE_UP_DEFENSE, BattlePosition.FACE_DOWN_DEFENSE));
            pendingAttack = new int[]{pendingAttack[0], pendingAttack[1], pendingAttack[2], 1};   // 4e case : retourné
        }
        if (!forcedBattle && sealedAttack != attackSerial && straightAttack != attackSerial && openWindow("damage_calc", state.turnPlayer(), Flow.DAMAGE_CALC)) return;   // (EDOPro : calcul immédiat)
        damageCalculation();
    }

    private List<Integer> lastBattle = List.of();                        // uid des monstres du dernier calcul des dommages
    private int lastAttacker;                                            // … et le joueur qui attaquait

    /** ATK de l'attaquant pour le calcul des dommages, ou sa DEF s'il attaque en Défense (Big Benkei). */
    private int attackStat(CardInstance atk) {
        return atk.position() == BattlePosition.FACE_UP_DEFENSE && restricted(atk, EffectParts.RestrictionKind.ATTACKS_WITH_DEF)
                ? effectiveDef(atk) : effectiveAtk(atk);
    }

    private boolean piercing(CardInstance atk) {
        return restricted(atk, EffectParts.RestrictionKind.PIERCING)
                || Integer.valueOf(atk.incarnation()).equals(synchroPiercing.get(atk.uid)) && !effectsNegated(atk);
    }

    private void damageCalculation() {
        if (pendingAttack == null) { backToBattleStep(); return; }   // attaque annulée pendant la Damage Step (Cyber Ogre)
        CardInstance atk = state.card(pendingAttack[0]);
        CardInstance def = pendingAttack[1] == Action.DeclareAttack.DIRECT ? null : state.card(pendingAttack[1]);
        boolean flipped = pendingAttack.length > 3;
        // null : un Jeton détruit (pendant la fenêtre) n'existe plus
        if (atk == null || atk.zone() != ZoneType.MONSTER_ZONE || (def == null && pendingAttack[1] != Action.DeclareAttack.DIRECT)
                || (def != null && def.zone() != ZoneType.MONSTER_ZONE)) {
            backToBattleStep();
            return;
        }
        // plusieurs Unions protègent un monstre qui va être détruit : son contrôleur choisit laquelle (avant toute modification)
        for (CardInstance v : battleLosers(atk, def)) {
            List<CardInstance> subs = equipSubstitutes(v, true);
            boolean may = mayDecline(v) || tributesInstead(v) || allOptional(v, subs);
            Integer first = unionChoice.get(v.uid);
            if (first != null && first >= 0 && detachesTwo(v) && !secondUnit.containsKey(v.uid)) {
                List<CardInstance> rest = v.overlayUnits().stream().filter(u -> u.uid != first).toList();
                if (rest.size() > 1) {
                    pendingSecondUnit = v.uid;
                    pendingSelect = new PendingDecision.SelectCards(v.controller(), "ygocraft.select.detach",
                            rest.stream().map(c -> c.uid).toList(), rest.stream().map(c -> c.data.id()).toList(), 1, 1);
                    return;
                }
            }
            if (subs.isEmpty() || subs.size() < 2 && !may || unionChoice.containsKey(v.uid)) continue;
            pendingUnionVictim = v.uid;
            pendingSelect = new PendingDecision.SelectCards(substituteChooser(v, subs), tributesInstead(v) ? "ygocraft.select.tribute_instead" : mayDecline(v) || allOptional(v, subs) ? substitutePrompt(v, subs) : "ygocraft.select.union_substitute",
                    subs.stream().map(c -> c.uid).toList(), subs.stream().map(c -> c.data.id()).toList(), may ? 0 : 1, 1);
            return;
        }
        for (CardInstance v : battleLosers(atk, def)) {
            int p = v.controller();
            List<CardInstance> guards = graveGuardAsked[p] == attackSerial ? List.of() : graveGuards(v);
            if (guards.isEmpty()) continue;
            graveGuardAsked[p] = attackSerial;
            guardChoice.remove(p);
            pendingGuard = p;
            pendingSelect = new PendingDecision.SelectCards(p, "ygocraft.select.destroy_instead",
                    guards.stream().map(c -> c.uid).toList(), guards.stream().map(c -> c.data.id()).toList(), 0, 1);
            return;
        }
        for (CardInstance v : battleLosers(atk, def)) {
            if (!mayBePlacedAsSpell(v) || Integer.valueOf(attackSerial).equals(spellAsked.get(v.uid))) continue;
            spellAsked.put(v.uid, attackSerial);
            spellDeclined.remove(v.uid);
            pendingSpellVictim = v.uid;
            pendingSelect = new PendingDecision.SelectCards(v.controller(), "ygocraft.select.place_as_spell",
                    List.of(v.uid), List.of(v.data.id()), 0, 1);
            return;
        }
        // « you can put … on top of the Deck » (Storm Caller) : demandé avant toute modification
        for (CardInstance v : battleLosers(atk, def)) {
            CardInstance killer = v == atk ? def : atk;
            if (killer == null || killer.controller() == v.controller() || deckTopChoice.containsKey(v.uid)
                    || !restricted(killer, EffectParts.RestrictionKind.BATTLE_VICTIMS_MAY_GO_TO_DECK_TOP)) continue;
            pendingDeckTopVictim = v.uid;
            pendingSelect = new PendingDecision.SelectCards(killer.controller(), "ygocraft.select.victim_deck_top",
                    List.of(v.uid), List.of(v.data.id()), 0, 1);
            return;
        }
        setTiming(DamageStepTiming.CALCULATION);
        lastBattle = def == null ? List.of(atk.uid) : List.of(atk.uid, def.uid);
        lastAttacker = atk.controller();
        battleStats.clear();
        for (int uid : lastBattle) battleStats.put(uid, new int[]{effectiveAtk(state.card(uid)), effectiveDef(state.card(uid))});
        turnBattlers.put(atk.uid, new int[]{atk.incarnation(), state.turnNumber()});
        phaseBattlers.put(atk.uid, atk.incarnation());
        if (def != null) turnBattlers.put(def.uid, new int[]{def.incarnation(), state.turnNumber()});
        if (def != null) phaseBattlers.put(def.uid, def.incarnation());
        if (askPendulumGuard(atk, def)) return;
        boolean weaker = def != null && def.position().isDefense() && attackStat(atk) < effectiveDef(def);   // Destruction Punch
        List<CardInstance> destroyed = new ArrayList<>();
        // Ancient Lamp : l'attaquant peut être renvoyé sur un monstre de son propre camp
        int attacker = atk.controller(), defender = def == null ? DuelState.opponentOf(atk.controller()) : def.controller();
        int a = attackStat(atk);
        if (def == null) {
            battleDamage(defender, a, atk.uid);
        } else if (def.position().isAttack()) {
            int d = effectiveAtk(def);
            if (a > d) { destroyed.add(def); battleDamage(defender, a - d, atk.uid); }
            else if (a < d) { destroyed.add(atk); battleDamage(attacker, d - a, def.uid); }
            else if (a > 0) { destroyed.add(atk); destroyed.add(def); }
        } else {
            int d = effectiveDef(def);
            if (a > d) {
                destroyed.add(def);
                if (piercing(atk)) battleDamage(defender, a - d, atk.uid);   // perce-défense
            }
            else if (a < d) battleDamage(attacker, d - a, def.uid);
        }
        if (def != null)                                    // « un monstre qui attaque cette carte… » (Electric Lizard, Steel Scorpion)
            for (EffectDefinition e : effectsOf(def))
                if (e.afterBeingAttacked() != null && def.isFaceUp())
                    {
                    CardInstance by = atk;
                    asEffectOf(def.controller(), () -> e.afterBeingAttacked().apply(new Ctx(def, def.controller(), List.of()), by));
                }
        state.setDamageTiming(DamageStepTiming.AFTER_CALCULATION);      // événement émis après les destructions (voir plus bas)
        revertTempMods(EffectContext.Until.END_OF_DAMAGE_CALCULATION);      // « during damage calculation only »
        // FLIP d'un monstre retourné par l'attaque puis détruit : annulé par Twin-Headed Wolf / Dark Ruler Ha Des
        if (flipped && !(destroyed.contains(def) && victimNegatedBy(def, atk))) queueFlipTriggers(def);
        destroyed.removeIf(this::survivesBattle);
        // Après le calcul (EDOPro) : les détruits restent sur le Terrain, intouchables, le temps des déclencheurs de ce
        // moment (FLIP, dommages, Merrowgeist) ; ils ne partent qu'à la fin de la Damage Step
        Map<CardInstance, Integer> onField = new HashMap<>();
        for (CardInstance c : destroyed) { onField.put(c, c.incarnation()); doomed.add(c.uid); }
        pendingBattleDestructions = () -> destroyBattleLosers(atk, def, destroyed, onField, weaker);
        if (!doomed.isEmpty()) events.add(new DuelEvent.PhaseChanged(Phase.BATTLE, BattleStep.DAMAGE, DamageStepTiming.DESTRUCTION_PENDING));
        if (state.isOver() || !openWindow("after_calc", state.turnPlayer(), Flow.DAMAGE_DESTROY)) endDamageStep();
    }

    /** Détruits au combat encore sur le Terrain, entre le calcul des dommages et la fin de la Damage Step. */
    private final Set<Integer> doomed = new HashSet<>();
    private final Set<Integer> doomedToDeck = new HashSet<>();   // Evigishki Merrowgeist
    private Runnable pendingBattleDestructions;

    private void endDamageStep() {
        Runnable r = pendingBattleDestructions;
        pendingBattleDestructions = null;
        if (r != null) r.run();
    }

    private void destroyBattleLosers(CardInstance atk, CardInstance def, List<CardInstance> destroyed,
                                     Map<CardInstance, Integer> onField, boolean weaker) {
        doomed.clear();
        if (state.battleStep() == BattleStep.DAMAGE) {
            // « après le calcul » : relevé avec la fin de la Damage Step (les scripts voient les détruits au Cimetière)
            events.add(new DuelEvent.PhaseChanged(Phase.BATTLE, BattleStep.DAMAGE, DamageStepTiming.AFTER_CALCULATION));
            setTiming(DamageStepTiming.END);
        }
        // lus AVANT les destructions : « détruit le monstre qui combat le monstre équipé » vaut aussi si celui-ci meurt
        Ctx slaysDef = def == null ? null : restrictionSource(atk, EffectParts.RestrictionKind.DESTROYS_BATTLE_OPPONENTS);
        Ctx slaysAtk = def == null ? null : restrictionSource(def, EffectParts.RestrictionKind.DESTROYS_BATTLE_OPPONENTS);
        Set<Integer> handKills = new HashSet<>();
        for (CardInstance c : destroyed) {
            CardInstance other = c == atk ? def : atk;
            if (other != null && restricted(other, EffectParts.RestrictionKind.BATTLE_VICTIMS_TO_HAND)
                    || restricted(c, EffectParts.RestrictionKind.DESTROYED_TO_HAND)) handKills.add(c.uid);
        }
        Set<Integer> guardsUsed = new HashSet<>();
        for (CardInstance c : destroyed) {
            if (c.position() == null || c.incarnation() != onField.get(c)) continue;   // déjà parti du Terrain (effet résolu pendant le combat)
            if (spendsCounterInstead(c, EffectParts.RestrictionKind.COUNTER_INSTEAD_OF_BATTLE_DESTRUCTION)) continue;   // Des Mosquito
            if (!savedBySpellCounters(List.of(c)).isEmpty()) continue;
            CardInstance guard = state.card(guardChoice.getOrDefault(c.controller(), -1));
            if (guard != null && (guard.zone() == ZoneType.GRAVEYARD || guardsUsed.contains(guard.uid)) && !noBanishing()
                    && (guardsUsed.contains(guard.uid) || guardsFromGrave(guard, c))) {
                if (guardsUsed.add(guard.uid)) moveCard(guard, ZoneType.BANISHED, -1);
                continue;
            }
            if (spendsGuardCounter(c)) continue;                                  // Card Guard
            CardInstance sub = battleSubstitute(c);             // ex. Relinquished : le monstre équipé est détruit à sa place
            if (sub != null) for (CardInstance other : otherSubstitutes(c)) {           // War Arms : tous les monstres équipés
                if (other == sub || !other.zone().isOnField()) continue;
                events.add(new DuelEvent.CardDestroyed(other.uid, false));
                graveByEffect(other);
            }
            if (sub == null) sub = equipSubstitute(c, true);     // monstre Union : l'Union est détruite à sa place
            if (sub != null && hasOwnRule(sub, EffectParts.RestrictionKind.RETURNS_TO_HAND_AS_SUBSTITUTE)) {   // Vicious Claw
                moveBackByEffect(sub, ZoneType.HAND, -1);
                continue;
            }
            if (sub != null && sub.zone() == ZoneType.MONSTER_ZONE && tributesInstead(c)) {   // Cusillu : Sacrifice, LP adverses divisés par 2
                recordTribute(sub, c.controller());
                events.add(new DuelEvent.TributedByEffect(sub.uid));
                graveByEffect(sub);
                int foe = DuelState.opponentOf(c.controller());
                changeLp(foe, -(state.player(foe).lifePoints() / 2));
                continue;
            }
            if (sub != null) {
                payGuard(sub, c);
                useSubstitute(sub, c, mayDecline(c));
                continue;
            }
            if (setInsteadOfDestruction(c)) continue;                              // Tiki Soul (au combat : par l'adversaire)
            events.add(new DuelEvent.CardDestroyed(c.uid, true));
            CardInstance killer = c == atk ? def : atk;                // monstre détruit au combat PAR l'autre
            boolean negated = killer != null && victimNegatedBy(c, killer);
            boolean banished = killer != null && restricted(killer, EffectParts.RestrictionKind.BANISH_BATTLE_VICTIMS)   // Lesser Fiend
                    || hasOwnRule(c, EffectParts.RestrictionKind.DEPARTED_BANISH) || marked(banishOnDestroy, c);
            banished &= !banishForbidden(killer != null && restricted(killer, EffectParts.RestrictionKind.BANISH_BATTLE_VICTIMS)
                    ? killer.controller() : c.controller());                          // Chaos Hunter chez l'adversaire de qui bannit
            BattlePosition lastPosition = c.position();
            if (killer != null && killer.controller() != c.controller() && isSynchro(c))
                synchroKills.add(state.turnNumber() + ":" + killer.controller());
            if (killer != null && !lastPosition.isAttack() && killer.controller() != c.controller())
                defenseKills.add(state.turnNumber() + ":" + killer.controller());
            boolean toDeck = !banished && !stuckOnField(c) && restricted(c, EffectParts.RestrictionKind.BATTLE_VICTIMS_SHUFFLED_INTO_DECK);   // Grave Protector
            toDeck |= !banished && !stuckOnField(c) && doomedToDeck.contains(c.uid);   // Merrowgeist
            toDeck |= !banished && !stuckOnField(c) && killer != null && counter(killer, EffectContext.VICTIMS_TO_DECK_COUNTER) > 0;   // Dracocension
            boolean toHand = !banished && !toDeck && !stuckOnField(c) && handKills.contains(c.uid);   // Battleguard Rage
            boolean onTop = !banished && !toDeck && !toHand && !stuckOnField(c) && (deckTopChoice.getOrDefault(c.uid, false)
                    || killer != null && restricted(killer, EffectParts.RestrictionKind.BATTLE_VICTIMS_TO_DECK_TOP));   // Ritual of Destruction
            boolean onBottom = !banished && !toDeck && !toHand && !onTop && !stuckOnField(c) && killer != null
                    && restricted(killer, EffectParts.RestrictionKind.BATTLE_VICTIMS_TO_DECK_BOTTOM);              // Amazoness Trainee
            if (toHand) moveBackByEffect(c, ZoneType.HAND, -1);
            else if (onTop) moveBackByEffect(c, ZoneType.DECK, 0);
            else if (onBottom) moveBackByEffect(c, ZoneType.DECK, -1);
            else if (toDeck && !banished) moveBackByEffect(c, ZoneType.DECK, -1);
            else moveCard(c, banished ? ZoneType.BANISHED : ZoneType.GRAVEYARD, -1);
            if (toDeck && c.zone() == ZoneType.DECK) state.shuffleDeck(c.owner, rng);
            if (c.zone() == ZoneType.GRAVEYARD)                  // Helpoemer, Winged Sage Falcos
                battleGraves.put(c.uid, new int[]{c.incarnation(), lastPosition.ordinal()});
            if (c.zone() == ZoneType.GRAVEYARD)                  // « détruit au combat » retenu au Cimetière (Skyscraper 2 - Hero City)
                cardCounters.put(c.uid + ":destroyed_by_battle", new int[]{c.incarnation(), 1});
            destroyers.put(c.uid, new int[]{c.incarnation(), DuelState.opponentOf(leftFieldController.getOrDefault(c, c.owner))});
            if (negated && c.zone() != ZoneType.DECK) negatedVictims.put(c.uid, c.incarnation());
            if (killer != null) battleKills.computeIfAbsent(killer.uid, k -> new ArrayList<>()).add(c.uid);
            runBattleDestructionWatches(c);
        }
        unionChoice.clear();
        guardChoice.clear();
        secondUnit.clear();
        battleSurvivors.clear();
        deckTopChoice.clear();
        doomedToDeck.clear();
        for (Object[] h : afterCalculation)                                   // Fake Explosion
            if ((int) h[0] == attackSerial) laterEffects.add(new Object[]{h[1], h[2], h[3]});
        afterCalculation.clear();
        if (punch != null && weaker) new Ctx(punch, punchController, List.of()).destroy(atk);
        else if (def != null) continuousPunch(atk, def);
        if (def != null) { destroyBattleOpponent(slaysDef, def); destroyBattleOpponent(slaysAtk, atk); }
        // Fin de la Damage Step (EDOPro) : les déclencheurs nés du combat se placent et se résolvent AVANT d'en sortir
        // (seuls les effets « allowedInDamageStep » peuvent répondre)
        checkStateBased();                                    // ex. Équipements du détruit : au Cimetière avec lui
        if (state.isOver() || !openWindow("after_battle", state.turnPlayer(), Flow.DAMAGE_END)) leaveDamageStep();
    }

    /**
     * Continuous Destruction Punch (fin du Damage Step, sans chaîne) : l'attaquant adverse est détruit si le monstre
     * attaqué, toujours sur le Terrain en Défense, a une DEF supérieure à son ATK (valeurs à ce moment, référence EDOPro).
     */
    private void continuousPunch(CardInstance atk, CardInstance def) {
        if (atk.zone() != ZoneType.MONSTER_ZONE || def.zone() != ZoneType.MONSTER_ZONE || !def.position().isDefense()
                || def.controller() == atk.controller() || attackStat(atk) >= effectiveDef(def)) return;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || src.controller() != def.controller() || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src)) {
                if (e.restriction() == null || e.restriction().kind() != EffectParts.RestrictionKind.DESTROYS_WEAKER_ATTACKERS) continue;
                Ctx ctx = new Ctx(src, src.controller(), List.of());
                if (!e.restriction().affected().test(ctx, def)) continue;
                ctx.destroy(atk);
                return;
            }
        }
    }

    /** Kaminote Blow : {@code foe}, encore sur le Terrain, a combattu {@code mine} concerné par DESTROYS_BATTLE_OPPONENTS : détruit. */
    private void destroyBattleOpponent(Ctx k, CardInstance foe) {
        if (k != null && foe.zone() == ZoneType.MONSTER_ZONE && !state.isOver()) k.destroy(foe);
    }

    /** Contexte de la 1re source (restriction « ce tour » ou carte face recto non annulée) dont {@code kind} concerne {@code target}. */
    private Ctx restrictionSource(CardInstance target, EffectParts.RestrictionKind kind) {
        for (Object[] f : floatingRestrictions) {
            Ctx c = new Ctx((CardInstance) f[3], (int) f[4], List.of());
            if ((int) f[0] >= state.turnNumber() && f[1] == kind && ((EffectParts.CardFilter) f[2]).test(c, target)) return c;
        }
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || effectsNegated(src)) continue;
            Ctx c = new Ctx(src, src.controller(), List.of());
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == kind && e.restriction().affected().test(c, target)) return c;
        }
        return null;
    }

    private final List<Object[]> battleWatches = new ArrayList<>();   // {carte, incarnation, source, contrôleur, effet} (Cobra Jar)
    private final List<Object[]> destructionWatches = new ArrayList<>();   // même forme, toute destruction (Ojama Trio)
    /** « Ne peut pas être Sacrifié » : uid → {incarnation, 1 = pour une Invocation Sacrifice seulement, 2 = aucun Sacrifice}. */
    private final Map<Integer, int[]> untributable = new HashMap<>();
    private final int[] diceRerollGranted = {-1, -1}, diceRerollUsed = {-1, -1};   // Dice Re-Roll : n° du tour

    /** Ce monstre ne peut pas être Sacrifié ({@code forTributeSummon} : pour une Invocation Sacrifice). Bots compris. */
    public boolean cannotBeTributed(CardInstance c, boolean forTributeSummon) {
        if (doomed.contains(c.uid)) return true;
        if (restricted(c, EffectParts.RestrictionKind.CANNOT_BE_TRIBUTED)) return true;            // Grapple Blocker
        if (!forTributeSummon && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && !effectsNegated(c)
                && hasOwnRule(c, EffectParts.RestrictionKind.CANNOT_BE_TRIBUTED_BY_EFFECTS)) return true;   // Diabolos
        int[] u = untributable.get(c.uid);
        return u != null && u[0] == c.incarnation() && c.zone() == ZoneType.MONSTER_ZONE && (u[1] == 2 || (u[1] == 3 ? !forTributeSummon : forTributeSummon))
                && (u.length < 3 || u[2] == state.turnNumber());
    }

    /** Effets « chaque fois que ce monstre est détruit » posés par une autre carte : appliqués sans chaîne (Ojama Trio). */
    private void runDestructionWatches(List<DuelEvent> happened) {
        if (destructionWatches.isEmpty()) return;
        for (DuelEvent ev : happened) {
            if (!(ev instanceof DuelEvent.CardDestroyed cd)) continue;
            for (Object[] w : List.copyOf(destructionWatches)) {
                CardInstance c = (CardInstance) w[0];
                if (c.uid != cd.uid()) continue;
                destructionWatches.remove(w);
                asEffectOf((int) w[3], () -> ((EffectParts.Resolution) w[4]).resolve(new Ctx((CardInstance) w[2], (int) w[3], List.of(c))));
            }
        }
        destructionWatches.removeIf(w -> ((CardInstance) w[0]).zone() != ZoneType.MONSTER_ZONE
                || ((CardInstance) w[0]).incarnation() != (int) w[1]);       // parti autrement : oublié
    }

    private List<DuelEvent> happening;                               // événements que collectTriggers examine, sinon null

    /** {dernier tour, source, contrôleur, action} : voir {@link EffectContext#watchEvents}. */
    private final List<Object[]> eventWatches = new ArrayList<>();

    @SuppressWarnings("unchecked")
    private void runEventWatches(List<DuelEvent> happened) {
        eventWatches.removeIf(w -> (int) w[0] < state.turnNumber());
        var before = happening;
        happening = happened;                       // l'observateur peut lire tout le lot (Maxx "C" : une pioche par lot)
        for (Object[] w : List.copyOf(eventWatches)) {
            Ctx ctx = new Ctx((CardInstance) w[1], (int) w[2], List.of());
            asEffectOf(ctx.controller, () -> {
                if (happened.stream().anyMatch(ev -> ((java.util.function.BiPredicate<EffectContext, DuelEvent>) w[3]).test(ctx, ev))) eventWatches.remove(w);
            });
        }
        happening = before;
    }

    /** Effets « quand ce monstre est détruit au combat » posés par une autre carte : appliqués tout de suite, sans chaîne. */
    private void runBattleDestructionWatches(CardInstance c) {
        battleLosses.add(new Object[]{c, leftFieldController.getOrDefault(c, c.owner)});
        for (Object[] w : List.copyOf(battleWatches)) {
            if (w[0] != c) continue;
            battleWatches.remove(w);
            asEffectOf((int) w[3], () -> ((EffectParts.Resolution) w[4]).resolve(new Ctx((CardInstance) w[2], (int) w[3], List.of())));
        }
        battleWatches.removeIf(w -> ((CardInstance) w[0]).incarnation() != (int) w[1]);   // parti autrement : oublié
    }

    /** Nombre d'attaques permises à ce monstre pendant chaque Battle Phase (2 s'il peut « attaquer deux fois »). */
    private int fusionMaterialCount(CardInstance c) {
        Object[] f = fusions.get(c.uid);
        return f != null && (int) f[0] == c.incarnation() ? ((List<?>) f[1]).size() : 0;
    }

    private boolean specialSummoned(CardInstance c) {
        int[] s = c == null ? null : turnSummons.get(c.uid);
        return s != null && s[0] == c.incarnation() && s[2] == 1;
    }

    /** Cible déjà attaquée (partie du Terrain depuis) : était-elle Invoquée Spécialement ? */
    private boolean wasSpecial(int uid) {
        int[] s = turnSummons.get(uid);
        return s != null && s[2] == 1;
    }

    private final Map<Integer, int[]> addedAttacks = new HashMap<>();   // uid → {incarnation, tour, attaques en plus}

    private int attacksAllowed(CardInstance atk) {
        if (restricted(atk, EffectParts.RestrictionKind.ATTACKS_ALL_MONSTERS)) {    // Asura Priest : chaque monstre une fois
            Set<Integer> done = attackedTargets.getOrDefault(atk.uid, Set.of());
            long remaining = state.player(DuelState.opponentOf(atk.controller())).monsters().stream()
                    .filter(m -> !done.contains(m.uid)).count();
            return Math.max(1, done.size() + (int) remaining);
        }
        if (restricted(atk, EffectParts.RestrictionKind.ATTACKS_ALL_LIGHT_MONSTERS)) {
            Set<Integer> done = attackedTargets.getOrDefault(atk.uid, Set.of());
            long remaining = state.player(DuelState.opponentOf(atk.controller())).monsters().stream()
                    .filter(m -> !done.contains(m.uid) && isLightTarget(m)).count();
            return Math.max(1, done.size() + (int) remaining);
        }
        if (restricted(atk, EffectParts.RestrictionKind.ATTACKS_ALL_SPECIAL_SUMMONED)) {
            Set<Integer> done = attackedTargets.getOrDefault(atk.uid, Set.of());
            if (done.stream().allMatch(this::wasSpecial)) {
                long remaining = state.player(DuelState.opponentOf(atk.controller())).monsters().stream()
                        .filter(m -> !done.contains(m.uid) && specialSummoned(m)).count();
                if (done.size() + remaining > 1) return (int) (done.size() + remaining);
            }
        }
        int[] second = cardCounters.get(atk.uid + ":" + EffectContext.SECOND_ATTACK_COUNTER);
        int base = restricted(atk, EffectParts.RestrictionKind.SECOND_ATTACK) || second != null && second[0] == atk.incarnation() ? 2 : 1;
        if (restricted(atk, EffectParts.RestrictionKind.THIRD_ATTACK)) base = 3;          // Hydra Viper
        if (restricted(atk, EffectParts.RestrictionKind.TWO_ATTACKS_ON_MONSTERS)) base = Math.max(base, 2);
        if (restricted(atk, EffectParts.RestrictionKind.THREE_ATTACKS_ON_MONSTERS)) base = 3;
        if (restricted(atk, EffectParts.RestrictionKind.ATTACKS_MONSTERS_PER_FUSION_MATERIAL)                  // Chimeratech Overdragon
                && (atk.attacksThisTurn() == 0 || attackedTargets.containsKey(atk.uid))) base = Math.max(base, fusionMaterialCount(atk));
        if (restricted(atk, EffectParts.RestrictionKind.ATTACKS_PER_FUSION_MATERIAL)) base = Math.max(base, fusionMaterialCount(atk));   // Frightfur Wolf
        if (restricted(atk, EffectParts.RestrictionKind.EXTRA_ATTACK_PER_EQUIP))   // Armed Samurai - Ben Kei
            base += (int) equipBonus.entrySet().stream().filter(en -> en.getValue()[0] == atk.uid && state.card(en.getKey()) != null
                    && state.card(en.getKey()).zone().isOnField() && state.card(en.getKey()).isFaceUp()).count();
        if (restricted(atk, EffectParts.RestrictionKind.EXTRA_ATTACK_PER_COPY_IN_GRAVEYARD))   // Chain Thrasher
            base += (int) state.player(atk.controller()).graveyard().stream().filter(g -> g.data.name().equals(atk.data.name())).count();
        if (anyDeclares(EffectParts.RestrictionKind.EQUIPPED_ATTACKS_PER_GRAVE_MATCH))          // Beacon of White
            for (var en : equipBonus.entrySet()) {
                CardInstance eq = en.getValue()[0] == atk.uid ? state.card(en.getKey()) : null;
                if (eq == null || !eq.zone().isOnField() || !eq.isFaceUp() || effectsNegated(eq)
                        || !hasOwnRule(eq, EffectParts.RestrictionKind.EQUIPPED_ATTACKS_PER_GRAVE_MATCH)) continue;
                base = Math.max(base, (int) state.player(eq.controller()).graveyard().stream()
                        .filter(g -> ownRuleAllows(eq, EffectParts.RestrictionKind.EQUIPPED_ATTACKS_PER_GRAVE_MATCH, g)).count());
            }
        int[] more = addedAttacks.get(atk.uid);                                 // Chimeratech Rampage Dragon
        if (more != null && more[0] == atk.incarnation() && more[1] == state.turnNumber()) base += more[2];
        int[] x = extraAttacks.get(atk.uid);                                    // Combination Attack (pas cumulé, comme EDOPro)
        return x != null && x[0] == atk.incarnation() && x[1] == state.turnNumber() ? Math.max(base, 1 + x[2]) : base;
    }

    private void setTiming(DamageStepTiming t) {
        state.setDamageTiming(t);
        events.add(new DuelEvent.PhaseChanged(Phase.BATTLE, BattleStep.DAMAGE, t));
    }

    private List<CardInstance> otherSubstitutes(CardInstance c) {
        List<CardInstance> out = new ArrayList<>();
        if (c.isFaceUp()) for (EffectDefinition e : effectsOf(c))
            if (e.battleSubstitute() != null) out.addAll(e.battleSubstitute().others(new Ctx(c, c.controller(), List.of())));
        return out;
    }

    private CardInstance battleSubstitute(CardInstance c) {
        if (!c.isFaceUp()) return null;
        for (EffectDefinition e : effectsOf(c)) {
            if (e.battleSubstitute() == null) continue;
            CardInstance sub = e.battleSubstitute().pick(new Ctx(c, c.controller(), List.of()));
            if (sub != null && sub.zone().isOnField()) return sub;
        }
        return null;
    }

    private final Set<Integer> declinedScales = new HashSet<>();        // carte Pendule refusée pour toute la destruction groupée
    private Set<CardInstance> destroyGroup = Set.of();                  // cartes détruites ensemble (Ctx.destroyAll)

    /**
     * Monstre Union (« if the equipped monster would be destroyed …, destroy this card instead ») : la Carte d'Équipement
     * face recto, non annulée, qui serait détruite à la place de {@code m} (au combat si {@code battle}, sinon par un
     * effet), ou null. Avec plusieurs Unions qui le protègent, celle que le joueur a choisie ({@link #unionChoice}, sinon la
     * première) ; jamais une carte détruite en même temps.
     */
    private boolean guards(CardInstance guard, CardInstance m) {
        if (!guard.isFaceUp() || effectsNegated(guard) || state.player(guard.controller()).lifePoints() < 500) return false;
        for (EffectDefinition e : effectsOf(guard))
            if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.GUARDS_PAYING_500
                    && e.restriction().affected().test(new Ctx(guard, guard.controller(), List.of()), m)) return true;
        return false;
    }

    private boolean detachGuards(CardInstance guard, CardInstance m) {
        if (!guard.isFaceUp() || effectsNegated(guard)) return false;
        for (EffectDefinition e : effectsOf(guard))
            if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.GUARDS_BY_DETACHING
                    && e.restriction().affected().test(new Ctx(guard, guard.controller(), List.of()), m)) return true;
        return false;
    }

    private void payGuard(CardInstance sub, CardInstance victim) {
        if (guards(sub, victim)) new Ctx(sub, sub.controller(), List.of()).paying().payLifePoints(500);
    }

    /** Le substitut part : banni depuis le Cimetière, « envoyé » (Équipement facultatif) ou détruit. */
    /** {@code victim} peut s'équiper à {@code host} au lieu d'être détruite (Dragunity Javelin). */
    private boolean canHostInstead(CardInstance host, CardInstance victim) {
        if (host == victim || host.zone() != ZoneType.MONSTER_ZONE || !host.isFaceUp() || victim.zone() != ZoneType.MONSTER_ZONE
                || !victim.isFaceUp() || host.controller() != victim.controller() || effectsNegated(victim)
                || !hasOwnRule(victim, EffectParts.RestrictionKind.MAY_EQUIP_SELF_INSTEAD)
                || state.player(victim.controller()).freeSpellTrapZone() < 0) return false;
        for (EffectDefinition e : effectsOf(victim))
            if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.MAY_EQUIP_SELF_INSTEAD
                    && e.restriction().affected().test(new Ctx(victim, victim.controller(), List.of()), host)) return true;
        return false;
    }

    private String substitutePrompt(CardInstance victim, List<CardInstance> subs) {
        if (subs.size() == 1 && subs.getFirst() == deckBanishGuard(victim)) return "ygocraft.select.banish_deck_instead";   // Toon Kingdom
        if (subs.size() == 1 && subs.getFirst() == victim)
            return hasOwnRule(victim, EffectParts.RestrictionKind.MAY_REMOVE_COUNTER_INSTEAD) ? "ygocraft.select.remove_counter_instead" : "ygocraft.select.pay_500_instead";
        if (subs.stream().allMatch(s -> hasOwnRule(s, EffectParts.RestrictionKind.SENT_INSTEAD_OF_DESTRUCTION_GROUP))) return "ygocraft.select.send_instead_group";
        return subs.stream().allMatch(s -> canHostInstead(s, victim)) ? "ygocraft.select.equip_instead" : "ygocraft.select.destroy_instead";
    }

    private String spentCounter(CardInstance c) {
        return counter(c, EffectContext.KAIJU_COUNTER) > 0 ? EffectContext.KAIJU_COUNTER : "shown_counter";
    }

    private void useSubstitute(CardInstance sub, CardInstance victim, boolean may) {
        if (sub == deckBanishGuard(victim)) { banishDeckTop(sub, victim.controller()); return; }
        if (sub == victim && hasOwnRule(victim, EffectParts.RestrictionKind.MAY_REMOVE_COUNTER_INSTEAD)) {   // BOXer
            Ctx payer = new Ctx(victim, victim.controller(), List.of());
            payer.setCardCounter(victim, spentCounter(victim), payer.cardCounter(victim, spentCounter(victim)) - 1);
            return;
        }
        if (sub == victim) {                                                  // Archfiend Giant
            Ctx payer = new Ctx(victim, victim.controller(), List.of());
            payer.markUsedWhileFaceUp("toll");
            payer.paying().payLifePoints(500);
            return;
        }
        if (canHostInstead(sub, victim)) { new Ctx(victim, victim.controller(), List.of()).equipMonster(victim, sub); return; }
        if (sub.zone() == ZoneType.GRAVEYARD) { moveCard(sub, ZoneType.BANISHED, -1); return; }
        if (sub.zone() == ZoneType.DECK) {
            for (CardInstance src : state.player(victim.controller()).spellTraps())
                if (hasOwnRule(src, EffectParts.RestrictionKind.SEND_FROM_DECK_INSTEAD_IN_BATTLE)
                        && softOptUsed.add(src.uid + ":deck_substitute")) break;
            graveByEffect(sub);
            state.shuffleDeck(sub.owner, rng);
            return;
        }
        if (sub.zone() == ZoneType.OVERLAY) {
            softOptUsed.add(victim.uid + ":shared:" + EffectContext.DETACH_INSTEAD_USED);      // Wind-Up Zenmaines
            if (hasOwnRule(victim, EffectParts.RestrictionKind.MAY_DETACH_INSTEAD_IN_BATTLE))      // « When you do » (King Arthur)
                new Ctx(victim, victim.controller(), List.of()).setCardCounter(victim, EffectContext.DETACHED_INSTEAD_UNIT, sub.uid + 1);
            boolean two = detachesTwo(victim);
            graveByEffect(sub);
            if (two) {
                List<CardInstance> rest = victim.overlayUnits();
                Integer picked = secondUnit.remove(victim.uid);                 // combat : déjà choisi ; effet : demandé ici
                CardInstance second = rest.stream().filter(u -> picked != null && u.uid == picked).findFirst().orElse(null);
                if (second == null) second = picked != null || rest.size() == 1 ? rest.getFirst()
                        : new Ctx(victim, victim.controller(), List.of()).select(victim.controller(), "ygocraft.select.detach",
                                List.copyOf(rest), 1, 1).getFirst();
                graveByEffect(second);
            }
            if (hasOwnRule(victim, EffectParts.RestrictionKind.MAY_DETACH_ALL_INSTEAD)) {
                new ArrayList<>(victim.overlayUnits()).forEach(u -> moveCard(u, ZoneType.GRAVEYARD, -1));
                new Ctx(victim, victim.controller(), List.of()).halveBattleDamageThisTurn(victim.controller());
            }
            return;
        }
        if (sub.zone().isOnField() && hasOwnRule(victim, EffectParts.RestrictionKind.MAY_SEND_TARGET_INSTEAD)
                && ownRuleAllows(victim, EffectParts.RestrictionKind.MAY_SEND_TARGET_INSTEAD, sub)) {
            graveByEffect(sub);
            return;
        }
        if (sub.zone() == ZoneType.HAND && hasOwnRule(victim, EffectParts.RestrictionKind.MAY_SEND_INSTEAD)) {
            new Ctx(victim, victim.controller(), List.of()).paying().sendToGraveyard(sub);
            return;
        }
        if (sub.zone() == ZoneType.MONSTER_ZONE && hasOwnRule(victim, EffectParts.RestrictionKind.MAY_TRIBUTE_INSTEAD)) {
            recordTribute(sub, victim.controller());
            events.add(new DuelEvent.TributedByEffect(sub.uid));
            graveByEffect(sub);
            return;
        }
        if (sub.zone() == ZoneType.HAND) { new Ctx(victim, victim.controller(), List.of()).paying().discard(sub); return; }
        if (inPendulumZone(sub) || !(sub.zone() == ZoneType.SPELL_TRAP_ZONE && (may || optionalGuard(sub, victim))))
            events.add(new DuelEvent.CardDestroyed(sub.uid, false));
        graveByEffect(sub);
    }

    /** « you can Set it … instead » (Tiki Soul). shortcut: appliqué tout seul, demander au joueur si un cas l'exige. */
    private boolean setInsteadOfDestruction(CardInstance c) {
        return c.isTrapMonster() && restricted(c, EffectParts.RestrictionKind.SET_INSTEAD_OF_DESTRUCTION)
                && new Ctx(c, c.controller(), List.of()).returnTrapMonsterToSet(c);
    }

    private boolean bothBattlersDie() {
        if (pendingAttack == null || pendingAttack[1] == Action.DeclareAttack.DIRECT || state.damageTiming() == null) return false;
        CardInstance a = state.card(pendingAttack[0]), d = state.card(pendingAttack[1]);
        return a != null && d != null && battleLosers(a, d).size() > 1;
    }

    /** Qui répond à « you can … instead » : le contrôleur de la victime, sauf si seules des cartes adverses la remplacent. */
    private int substituteChooser(CardInstance victim, List<CardInstance> subs) {
        return !subs.isEmpty() && subs.stream().allMatch(s -> (hasOwnRule(s, EffectParts.RestrictionKind.SENT_INSTEAD_OF_ONE_DESTRUCTION)
                || hasOwnRule(s, EffectParts.RestrictionKind.OPTIONAL_LINKED_DESTROYED_INSTEAD))
                && s.controller() != victim.controller()) ? subs.getFirst().controller() : victim.controller();
    }

    /** Joueur dont l'effet détruit en ce moment ({@code -1} : au combat ou hors destruction) — « by your opponent's card effect ». */
    private int guardDestroyer = -1;

    private boolean optionalGuard(CardInstance guard, CardInstance m) {
        if (canHostInstead(guard, m)) return true;
        if (guard.equippedToUid() != null && guard.equippedToUid() == m.uid                     // Underground Arachnid
                && hasOwnRule(m, EffectParts.RestrictionKind.OPTIONAL_DESTROYS_EQUIP_INSTEAD_IN_BATTLE)) return true;
        if (!guard.isFaceUp() || effectsNegated(guard)) return false;
        for (EffectDefinition e : effectsOf(guard))
            if (e.restriction() != null && (e.restriction().kind() == EffectParts.RestrictionKind.OPTIONAL_DESTROYED_INSTEAD
                    || e.restriction().kind() == EffectParts.RestrictionKind.OPTIONAL_LINKED_DESTROYED_INSTEAD
                    || e.restriction().kind() == EffectParts.RestrictionKind.OPTIONAL_DESTROYED_INSTEAD_BY_EFFECT
                    || e.restriction().kind() == EffectParts.RestrictionKind.SCALE_SAVES_FIELD_FROM_OPPONENT && guardDestroyer != guard.controller()
                            && !restricted(guard, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT)
                    || e.restriction().kind() == EffectParts.RestrictionKind.SENT_INSTEAD_OF_LONE_MONSTER && destroyGroup.size() <= 1
                    || e.restriction().kind() == EffectParts.RestrictionKind.SENT_INSTEAD_OF_ONE_DESTRUCTION && destroyGroup.size() <= 1
                            && !bothBattlersDie()
                    || e.restriction().kind() == EffectParts.RestrictionKind.SENT_INSTEAD_OF_DESTRUCTION_GROUP && destroyGroup.size() <= 1)
                    && e.restriction().affected().test(new Ctx(guard, guard.controller(), List.of()), m)) return true;
        return false;
    }

    /** Tous les substituts sont « you can » : le joueur peut aussi n'en choisir aucun. */
    private boolean allOptional(CardInstance m, List<CardInstance> subs) {
        return !subs.isEmpty() && subs.stream().allMatch(s -> s.zone() == ZoneType.GRAVEYARD || s.zone() == ZoneType.OVERLAY
                || s.zone() == ZoneType.DECK || s == deckBanishGuard(m) || optionalGuard(s, m) || destroyableInstead(m).contains(s));
    }

    private CardInstance equipSubstitute(CardInstance m, boolean battle) {
        List<CardInstance> all = equipSubstitutes(m, battle);
        Integer chosen = unionChoice.get(m.uid);
        if (chosen != null && chosen < 0) return null;                    // « you can » refusé
        for (CardInstance c : all) if (chosen != null && c.uid == chosen) return c;
        return all.isEmpty() || tributesInstead(m) ? null : all.getFirst();      // « you can » : jamais sans choix
    }

    private final Set<Integer> declinedOther = new HashSet<>();   // Landwalker refusé pour la destruction simultanée en cours
    private final Map<Integer, Integer> unionChoice = new HashMap<>();   // monstre → Union choisie pour le combat en cours
    private final Map<Integer, int[]> battleStats = new HashMap<>();   // uid → {ATK, DEF} au dernier calcul des dommages
    private final Map<Integer, Boolean> deckTopChoice = new HashMap<>(); // victime → au-dessus du Deck (combat en cours)
    private final Map<Integer, int[]> equipLevels = new HashMap<>();     // Équipement → {incarnation, Niveaux ajoutés au monstre équipé}
    private int pendingDeckTopVictim = -1;
    private int pendingUnionVictim = -1;                                    // monstre dont le joueur choisit l'Union (combat)
    private final Map<Integer, Integer> secondUnit = new HashMap<>();   // victime → second Matériel (« detach 2 instead »)
    private int pendingSecondUnit = -1;

    private boolean detachesTwo(CardInstance m) {
        return m.isFaceUp() && m.overlayUnits().size() >= 2 && !effectsNegated(m)
                && hasOwnRule(m, EffectParts.RestrictionKind.MAY_DETACH_TWO_INSTEAD);
    }

    /** « If this card would be destroyed, remove 1 of its counters instead » : retire le compteur et renvoie vrai. */
    /** Card Guard : un Compteur de Garde posé par son effet part à la place de la carte (la propre pile de Card Guard ne protège pas). */
    private boolean spendsGuardCounter(CardInstance c) {
        int shield = counter(c, EffectContext.GUARD_SHIELD);
        if (shield <= 0 || counter(c, EffectContext.GUARD_COUNTER) <= 0) return false;
        Ctx ctx = new Ctx(c, c.controller(), List.of());
        ctx.setCardCounter(c, EffectContext.GUARD_COUNTER, counter(c, EffectContext.GUARD_COUNTER) - 1);
        ctx.setCardCounter(c, EffectContext.GUARD_SHIELD, shield - 1);
        return true;
    }

    private boolean spendsCounterInstead(CardInstance c, EffectParts.RestrictionKind rule) {
        if (!c.isFaceUp() || effectsNegated(c) || !hasOwnRule(c, rule)) return false;
        Ctx ctx = new Ctx(c, c.controller(), List.of());
        int n = ctx.cardCounter(c, "shown_counter");                 // CrvScriptsE.COUNTER
        if (n <= 0) return false;
        ctx.setCardCounter(c, "shown_counter", n - 1);
        return true;
    }

    /** Light and Darkness Dragon : effet Rapide obligatoire, ajouté tout de suite sur le maillon qui vient d'être activé. */
    private void chainMandatoryResponses() {
        if (!pendingTriggers.isEmpty()) return;
        for (CardInstance c : state.allCards()) {
            if (!c.zone().isOnField() || !c.isFaceUp() || effectsNegated(c)
                    || !hasOwnRule(c, EffectParts.RestrictionKind.MANDATORY_CHAIN_RESPONSE)) continue;
            for (EffectDefinition e : effectsOf(c))
                if (e.type() == EffectType.QUICK && !e.optional() && state.chain().accepts(e.speedFor(c.data))
                        && !(e.oncePerTurn() && softOptUsed.contains(softKey(c, e)))
                        && (state.battleStep() != BattleStep.DAMAGE || e.allowedInDamageStep())
                        && e.condition().test(new Ctx(c, c.controller(), List.of()))) {
                    if (e.oncePerTurn()) softOptUsed.add(softKey(c, e));
                    pushLink(c.controller(), c, e, List.of(), List.of(), 0, 0, false, List.of());
                    return;
                }
        }
    }

    private boolean tributesInstead(CardInstance m) {
        return m.isFaceUp() && hasOwnRule(m, EffectParts.RestrictionKind.TRIBUTE_INSTEAD_IN_BATTLE) && !effectsNegated(m);
    }

    /** {@code m} a une règle « you can … instead » : le joueur peut refuser le remplacement. */
    private boolean mayDecline(CardInstance m) {
        return m.isFaceUp() && (hasOwnRule(m, EffectParts.RestrictionKind.MAY_DESTROY_INSTEAD)
                || hasOwnRule(m, EffectParts.RestrictionKind.MAY_DISCARD_INSTEAD)
                || hasOwnRule(m, EffectParts.RestrictionKind.MAY_SEND_INSTEAD)
                || hasOwnRule(m, EffectParts.RestrictionKind.MAY_DETACH_INSTEAD)
                || hasOwnRule(m, EffectParts.RestrictionKind.MAY_DETACH_ALL_INSTEAD)
                || detachesTwo(m)
                || hasOwnRule(m, EffectParts.RestrictionKind.MAY_SEND_TARGET_INSTEAD)
                || hasOwnRule(m, EffectParts.RestrictionKind.MAY_DETACH_INSTEAD_IN_BATTLE)
                || hasOwnRule(m, EffectParts.RestrictionKind.MAY_DETACH_ANY_INSTEAD)
                || hasOwnRule(m, EffectParts.RestrictionKind.MAY_TRIBUTE_INSTEAD)
                || hasOwnRule(m, EffectParts.RestrictionKind.MAY_REMOVE_COUNTER_INSTEAD)
                || hasOwnRule(m, EffectParts.RestrictionKind.MAY_PAY_500_INSTEAD_OF_EFFECT)) && !effectsNegated(m)
                || m.isFaceUp() && restricted(m, EffectParts.RestrictionKind.GRANTS_DETACH_INSTEAD);
    }

    /** Hymn of Light : cartes du Cimetière qu'on peut bannir pour sauver ce Monstre Rituel. */
    private List<CardInstance> ritualGraveSavers(CardInstance m) {
        if (noBanishing() || m.zone() != ZoneType.MONSTER_ZONE || !m.isFaceUp() || !m.data.isMonster()
                || m.data.monster().frame() != com.ygocraft.engine.card.MonsterFrame.RITUAL) return List.of();
        return state.player(m.controller()).graveyard().stream()
                .filter(g -> hasOwnRule(g, EffectParts.RestrictionKind.GRAVE_SAVES_RITUALS)).toList();
    }

    /** Toutes les Unions qui protègent {@code m} (voir {@link #equipSubstitute}). */
    /** Autres cartes du Terrain que le contrôleur de {@code m} peut détruire à sa place (Deskbot 009, Kozmo Landwalker). */
    private List<CardInstance> destroyableInstead(CardInstance m) {
        var own = EffectParts.RestrictionKind.MAY_DESTROY_OWN_CARD_INSTEAD;
        var guards = EffectParts.RestrictionKind.GUARDS_BY_DESTROYING_OTHER;
        List<CardInstance> out = new ArrayList<>();
        if (!m.zone().isOnField() || !m.isFaceUp() || !anyDeclares(own) && !anyDeclares(guards)) return out;
        List<CardInstance> field = state.allCards().stream().filter(c -> c != m && c.controller() == m.controller() && c.zone().isOnField()
                && c.isFaceUp() && !destroyGroup.contains(c) && !restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT)).toList();
        if (hasOwnRule(m, own) && !effectsNegated(m)) for (CardInstance c : field) if (ownRuleAllows(m, own, c)) out.add(c);
        if (guardDestroyer == m.controller()) return out;                // « by battle or an opponent's card effect »
        for (CardInstance g : state.player(m.controller()).monsters()) {
            if (declinedOther.contains(g.uid) || !g.isFaceUp() || !hasOwnRule(g, guards) || effectsNegated(g) || !ownRuleAllows(g, guards, m)) continue;
            for (CardInstance c : field) if (ownRuleAllows(g, guards, c) && !out.contains(c)) out.add(c);
        }
        return out;
    }

    private List<CardInstance> equipSubstitutes(CardInstance m, boolean battle) {
        List<CardInstance> out = new ArrayList<>();
        if (m.zone().isOnField() && m.isFaceUp() && !effectsNegated(m) && hasOwnRule(m, EffectParts.RestrictionKind.MAY_DETACH_ANY_INSTEAD))
            state.player(m.controller()).monsters().forEach(x -> out.addAll(x.overlayUnits()));   // Xyz Territory
        if (m.zone().isOnField() && m.isFaceUp() && !effectsNegated(m) && hasOwnRule(m, EffectParts.RestrictionKind.MAY_REMOVE_COUNTER_INSTEAD)
                && counter(m, spentCounter(m)) > 0) out.add(m);                  // BOXer, Kyoutou Waterfront
        if (m.zone().isOnField() && m.isFaceUp() && anyDeclares(EffectParts.RestrictionKind.SCALE_SAVES_FIELD_FROM_OPPONENT))
            for (CardInstance guard : state.player(m.controller()).pendulumScales())        // Dinomist : toute carte du Terrain
                if (guard != m && !destroyGroup.contains(guard) && !declinedScales.contains(guard.uid)
                        && hasOwnRule(guard, EffectParts.RestrictionKind.SCALE_SAVES_FIELD_FROM_OPPONENT) && optionalGuard(guard, m)) out.add(guard);
        out.addAll(destroyableInstead(m));
        if (m.zone() != ZoneType.MONSTER_ZONE) return out;
        if (battle && deckBanishGuard(m) instanceof CardInstance kingdom) out.add(kingdom);   // Toon Kingdom (effets : destroyTogether)
        if (m.isFaceUp() && restricted(m, EffectParts.RestrictionKind.GRANTS_DETACH_INSTEAD)) out.addAll(m.overlayUnits());   // Maestroke
        if (!battle && m.isFaceUp() && !effectsNegated(m) && ownRuleAllows(m, EffectParts.RestrictionKind.MAY_PAY_500_INSTEAD_OF_EFFECT, m))
            out.add(m);                                                       // Archfiend Giant : lui-même (payer au lieu d'être détruit)
        if (m.isFaceUp() && !effectsNegated(m))                              // Zanji : un autre Six Samurai à sa place
            for (EffectDefinition e : effectsOf(m)) {
                if (e.restriction() == null || e.restriction().kind() != EffectParts.RestrictionKind.DESTROYS_INSTEAD_OF_SELF) continue;
                for (CardInstance other : state.player(m.controller()).monsters())
                    if (other != m && !destroyGroup.contains(other) && e.restriction().affected().test(new Ctx(m, m.controller(), List.of()), other))
                        out.add(other);
            }
        for (CardInstance guard : state.player(m.controller()).monsters())
            if (guard != m && !destroyGroup.contains(guard) && (guards(guard, m) || optionalGuard(guard, m))) out.add(guard);
        if (destroyGroup.size() <= 1)                                       // Lead Yoke (groupe : voir detachToSave)
            for (CardInstance guard : state.player(m.controller()).monsters())
                if (!guard.overlayUnits().isEmpty() && detachGuards(guard, m)) out.addAll(guard.overlayUnits());
        for (CardInstance guard : state.player(m.controller()).spellTraps())        // Pyramid of Wonders
            if (guard.isFaceUp() && hasOwnRule(guard, EffectParts.RestrictionKind.SENT_INSTEAD_OF_LONE_MONSTER) && optionalGuard(guard, m)
                    && !out.contains(guard)) out.add(guard);
        for (CardInstance guard : state.player(m.controller()).spellTraps())        // Yang Zing Prana (groupe : voir sendToSave)
            if (guard.isFaceUp() && hasOwnRule(guard, EffectParts.RestrictionKind.SENT_INSTEAD_OF_DESTRUCTION_GROUP) && optionalGuard(guard, m)
                    && !out.contains(guard)) out.add(guard);
        for (CardInstance guard : state.player(m.controller()).pendulumScales())    // Yosenju Shinchu L : « destroy this card instead »
            if (guard != m && !destroyGroup.contains(guard) && !declinedScales.contains(guard.uid) && optionalGuard(guard, m) && !out.contains(guard))
                out.add(guard);
        for (int p = 0; p < 2; p++)                                                 // Phantom Knights' Sword
            for (CardInstance guard : state.player(p).spellTraps())
                if (guard.isFaceUp() && !destroyGroup.contains(guard) && hasOwnRule(guard, EffectParts.RestrictionKind.OPTIONAL_LINKED_DESTROYED_INSTEAD)
                        && optionalGuard(guard, m) && !out.contains(guard)) out.add(guard);
        for (int p = 0; p < 2; p++)                                                 // Sinister Yorishiro : des deux côtés
            for (CardInstance guard : state.player(p).spellTraps())
                if (guard.isFaceUp() && hasOwnRule(guard, EffectParts.RestrictionKind.SENT_INSTEAD_OF_ONE_DESTRUCTION) && optionalGuard(guard, m)
                        && !out.contains(guard)) out.add(guard);
        if (m.isFaceUp() && !effectsNegated(m))                              // Dark Blade the Captain : la carte équipée, obligatoire
            for (EffectDefinition e : effectsOf(m)) {
                if (e.restriction() == null || e.restriction().kind() != EffectParts.RestrictionKind.EQUIPPED_DESTROYED_INSTEAD) continue;
                for (CardInstance eq : state.allCards())
                    if (eq.zone() == ZoneType.SPELL_TRAP_ZONE && Integer.valueOf(m.uid).equals(eq.equippedToUid()) && !destroyGroup.contains(eq)
                            && e.restriction().affected().test(new Ctx(m, m.controller(), List.of()), eq)) out.add(eq);
            }
        if (battle && m.isFaceUp() && !effectsNegated(m) && hasOwnRule(m, EffectParts.RestrictionKind.TRIBUTE_INSTEAD_IN_BATTLE)
                && !ruleActive(EffectParts.RestrictionKind.NO_TRIBUTES))
            for (CardInstance other : state.player(m.controller()).monsters())
                if (other != m && !destroyGroup.contains(other) && ownRuleAllows(m, EffectParts.RestrictionKind.TRIBUTE_INSTEAD_IN_BATTLE, other)
                        && new Ctx(m, m.controller(), List.of()).canBeTributed(other)) out.add(other);
        if (m.isFaceUp() && !effectsNegated(m) && hasOwnRule(m, EffectParts.RestrictionKind.MAY_TRIBUTE_INSTEAD)
                && !ruleActive(EffectParts.RestrictionKind.NO_TRIBUTES))                  // Hieratic Dragon of Asar
            for (CardInstance other : state.player(m.controller()).monsters())
                if (other != m && !destroyGroup.contains(other) && ownRuleAllows(m, EffectParts.RestrictionKind.MAY_TRIBUTE_INSTEAD, other)
                        && new Ctx(m, m.controller(), List.of()).canBeTributed(other)) out.add(other);
        if (m.isFaceUp() && !effectsNegated(m) && hasOwnRule(m, EffectParts.RestrictionKind.MAY_DETACH_INSTEAD))
            out.addAll(m.overlayUnits());                                     // Gachi Gachi Gantetsu : un Matériel à la place
        else if (m.isFaceUp() && !effectsNegated(m) && hasOwnRule(m, EffectParts.RestrictionKind.MAY_DETACH_ALL_INSTEAD)
                && !m.overlayUnits().isEmpty())
            out.add(m.overlayUnits().getFirst());                             // tous partent : une seule question
        else if (battle && m.isFaceUp() && !effectsNegated(m) && hasOwnRule(m, EffectParts.RestrictionKind.MAY_DETACH_INSTEAD_IN_BATTLE))
            out.addAll(m.overlayUnits());
        else if (detachesTwo(m)) out.addAll(m.overlayUnits());                // Archfiend Seraph : le second est demandé ensuite
        if (m.isFaceUp() && !effectsNegated(m) && hasOwnRule(m, EffectParts.RestrictionKind.MAY_SEND_TARGET_INSTEAD))   // Master Key Beetle
            for (CardInstance other : state.allCards())
                if (other != m && other.zone().isOnField() && other.controller() == m.controller()   // une cible protégée reste « envoyable »
                        && (!destroyGroup.contains(other) || restricted(other, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT))
                        && ownRuleAllows(m, EffectParts.RestrictionKind.MAY_SEND_TARGET_INSTEAD, other)) out.add(other);
        if (mayDecline(m))                                                    // Slingen, Power Tool Dragon
            for (EffectDefinition e : effectsOf(m)) {
                if (e.restriction() == null || e.restriction().kind() != EffectParts.RestrictionKind.MAY_DESTROY_INSTEAD) continue;
                for (CardInstance other : state.allCards())
                    if (other != m && other.zone().isOnField() && other.controller() == m.controller() && !destroyGroup.contains(other)
                            && e.restriction().affected().test(new Ctx(m, m.controller(), List.of()), other)) out.add(other);
            }
        if (m.isFaceUp() && !effectsNegated(m))                              // Gravekeeper's Visionary : défausser à la place
            for (EffectDefinition e : effectsOf(m)) {
                if (e.restriction() == null || e.restriction().kind() != EffectParts.RestrictionKind.MAY_DISCARD_INSTEAD
                        && e.restriction().kind() != EffectParts.RestrictionKind.MAY_SEND_INSTEAD) continue;
                for (CardInstance h : state.player(m.controller()).hand())
                    if (e.restriction().affected().test(new Ctx(m, m.controller(), List.of()), h)) out.add(h);
            }
        if (destroyGroup.size() <= 1) out.addAll(ritualGraveSavers(m));      // Hymn of Light (groupe : savedByGraveRitual)
        if (!battle && !noBanishing() && m.zone() == ZoneType.MONSTER_ZONE)   // Void Seer : se bannir du Cimetière à la place
            for (CardInstance g : state.player(m.controller()).graveyard())
                if (mayDeclare(g, EffectParts.RestrictionKind.BANISH_SELF_INSTEAD_OF_EFFECT))
                    for (EffectDefinition e : effectsOf(g))
                        if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.BANISH_SELF_INSTEAD_OF_EFFECT
                                && e.restriction().affected().test(new Ctx(g, m.controller(), List.of()), m)) { out.add(g); break; }
        if (!noBanishing() && m.isFaceUp() && !effectsNegated(m) && hasOwnRule(m, EffectParts.RestrictionKind.EQUIP_GRAVE_BANISH_SUBSTITUTE))
            for (CardInstance g : state.player(m.controller()).graveyard())     // Life Stream Dragon
                if (g.data.isSpell() && g.data.spellType() == SpellType.EQUIP) out.add(g);
        if (!noBanishing())                                                   // Koa'ki Meiru Ghoulungulate : bannir du Cimetière à la place
            for (CardInstance src : state.player(m.controller()).monsters()) {
                if (!src.isFaceUp() || effectsNegated(src)) continue;
                for (EffectDefinition e : effectsOf(src)) {
                    // shortcut: Empress ne protège que les monstres de son contrôleur (le texte dit « sur le Terrain »)
                    if (e.restriction() == null || e.restriction().kind() != EffectParts.RestrictionKind.GRAVE_BANISH_SUBSTITUTE
                            && !(!battle && e.restriction().kind() == EffectParts.RestrictionKind.GRAVE_BANISH_SUBSTITUTE_VS_EFFECT)
                            && !(e.restriction().kind() == EffectParts.RestrictionKind.LONE_GRAVE_BANISH_SUBSTITUTE && destroyGroup.size() <= 1
                                    && src != m)) continue;
                    Ctx k = new Ctx(src, src.controller(), List.of());
                    if (!e.restriction().affected().test(k, m)) continue;
                    for (CardInstance g : state.player(m.controller()).graveyard())
                        if (g.data.isMonster() && !out.contains(g) && e.restriction().affected().test(k, g)) out.add(g);
                }
            }
        if (battle && !cardRestrictionActive(EffectParts.RestrictionKind.NO_DECK_TO_GRAVEYARD))
            for (CardInstance src : state.player(m.controller()).spellTraps()) {          // Catapult Zone : depuis le Deck
            if (!src.isFaceUp() || effectsNegated(src) || softOptUsed.contains(src.uid + ":deck_substitute")) continue;
            for (EffectDefinition e : effectsOf(src)) {
                if (e.restriction() == null || e.restriction().kind() != EffectParts.RestrictionKind.SEND_FROM_DECK_INSTEAD_IN_BATTLE) continue;
                for (CardInstance d : state.player(m.controller()).deck())
                    if (e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), d)) out.add(d);
            }
        }
        for (CardInstance host : state.player(m.controller()).monsters())
            if (!destroyGroup.contains(host) && canHostInstead(host, m)) out.add(host);
        for (Map.Entry<Integer, int[]> en : equipBonus.entrySet()) {
            if (en.getValue()[0] != m.uid) continue;
            CardInstance eq = state.card(en.getKey());
            if (eq != null && eq.zone().isOnField() && m.isFaceUp() && !effectsNegated(m) && !destroyGroup.contains(eq)
                    && m.data.isMonster() && (hasOwnRule(m, EffectParts.RestrictionKind.DESTROYS_EQUIP_INSTEAD)   // Mermaid Archer
                    || battle && hasOwnRule(m, EffectParts.RestrictionKind.OPTIONAL_DESTROYS_EQUIP_INSTEAD_IN_BATTLE)))
                for (EffectDefinition e : effectsOf(m))
                    if (e.restriction() != null && (e.restriction().kind() == EffectParts.RestrictionKind.DESTROYS_EQUIP_INSTEAD
                            || battle && e.restriction().kind() == EffectParts.RestrictionKind.OPTIONAL_DESTROYS_EQUIP_INSTEAD_IN_BATTLE)
                            && e.restriction().affected().test(new Ctx(m, m.controller(), List.of()), eq)) { out.add(eq); break; }
            if (eq == null || !eq.zone().isOnField() || !eq.isFaceUp() || effectsNegated(eq) || destroyGroup.contains(eq)) continue;
            for (EffectDefinition e : effectsOf(eq)) {
                if (e.restriction() == null) continue;
                EffectParts.RestrictionKind k = e.restriction().kind();
                if ((k == EffectParts.RestrictionKind.DESTROYED_INSTEAD || (battle && k == EffectParts.RestrictionKind.DESTROYED_INSTEAD_IN_BATTLE)
                        || k == EffectParts.RestrictionKind.OPTIONAL_DESTROYED_INSTEAD
                        || (!battle && k == EffectParts.RestrictionKind.OPTIONAL_DESTROYED_INSTEAD_BY_EFFECT)
                        || (!battle && k == EffectParts.RestrictionKind.DESTROYED_INSTEAD_BY_EFFECT))
                        && e.restriction().affected().test(new Ctx(eq, eq.controller(), List.of()), m)) { out.add(eq); break; }
            }
        }
        return out;
    }

    /** Monstres que le calcul de dommages va détruire (même règle que {@link #damageCalculation}, sans effet de bord). */
    private List<CardInstance> battleLosers(CardInstance atk, CardInstance def) {
        // un combattant déjà parti (Bujingi Raven, après la destruction) : plus rien à détruire au combat
        if (def == null || def.zone() != ZoneType.MONSTER_ZONE || atk.zone() != ZoneType.MONSTER_ZONE) return List.of();
        DamageStepTiming now = state.damageTiming();
        state.setDamageTiming(DamageStepTiming.CALCULATION);   // « during damage calculation only » (Iron Core Armor)
        try {
            int a = attackStat(atk);
            if (def.position().isAttack()) {
                int d = effectiveAtk(def);
                return a > d ? List.of(def) : a < d ? List.of(atk) : a > 0 ? List.of(atk, def) : List.of();
            }
            return a > effectiveDef(def) ? List.of(def) : List.of();
        } finally {
            state.setDamageTiming(now);
        }
    }

    /** Le joueur {@code p} contrôle l'un des deux monstres du combat en cours, porteur de cette règle (Amazoness). */
    private boolean noBattleDamageForAnyone() {
        var kind = EffectParts.RestrictionKind.NO_BATTLE_DAMAGE_EITHER_PLAYER_IN_ITS_BATTLES;
        return battlerRule(0, kind) || battlerRule(1, kind);
    }

    private boolean battlerRule(int p, EffectParts.RestrictionKind kind) {
        if (pendingAttack == null) return false;
        CardInstance a = state.card(pendingAttack[0]);
        CardInstance d = pendingAttack[1] == Action.DeclareAttack.DIRECT ? null : state.card(pendingAttack[1]);
        return (a != null && a.zone() == ZoneType.MONSTER_ZONE && a.controller() == p && restricted(a, kind))
                || (d != null && d.zone() == ZoneType.MONSTER_ZONE && d.controller() == p && restricted(d, kind));
    }

    /** Stone Statue of the Aztecs / Piranha Army : dommages de combat doublés (2) ou non (1) pour {@code player} dans l'attaque en cours. */
    private int battleDamageFactor(int player, int sourceUid) {
        CardInstance atk = state.card(pendingAttack[0]);
        CardInstance other = pendingAttack[1] == Action.DeclareAttack.DIRECT ? null : state.card(pendingAttack[1]);
        for (CardInstance m : atk != null && other != null ? List.of(atk, other) : List.<CardInstance>of())   // Stoic Challenge
            if (player != m.controller() && restricted(m, EffectParts.RestrictionKind.DOUBLE_DAMAGE_IN_MONSTER_BATTLES)) return 2;
        if (atk == null || player == atk.controller()) {
            CardInstance tgt = pendingAttack[1] == Action.DeclareAttack.DIRECT ? null : state.card(pendingAttack[1]);
            return atk != null && tgt != null && restricted(tgt, EffectParts.RestrictionKind.DOUBLE_DAMAGE_WHEN_ATTACKED) ? 2 : 1;
        }
        return sourceUid == pendingAttack[0] && pendingAttack[1] == Action.DeclareAttack.DIRECT
                && restricted(atk, EffectParts.RestrictionKind.DOUBLE_DIRECT_ATTACK_DAMAGE) ? 2 : 1;
    }

    /** « Both players take any battle damage involving this card » (Fenrir) : chaque joueur, avec ses propres protections. */
    private void battleDamage(int player, int amount, int sourceUid) {
        boolean both = battlerRule(0, EffectParts.RestrictionKind.BOTH_TAKE_BATTLE_DAMAGE)
                || battlerRule(1, EffectParts.RestrictionKind.BOTH_TAKE_BATTLE_DAMAGE);
        battleDamageTo(player, amount, sourceUid);
        if (both) battleDamageTo(DuelState.opponentOf(player), amount, sourceUid);
    }

    /** Half Unbreak : les dommages de {@code player} impliquant {@code a} ou {@code b} sont divisés par 2 (arrondi au supérieur). */
    private int halvedForOwn(int player, int amount, CardInstance a, CardInstance b) {
        for (Object[] f : floatingRestrictions) {
            if ((int) f[0] < state.turnNumber() || f[1] != EffectParts.RestrictionKind.HALVE_OWN_BATTLE_DAMAGE_WITH || (int) f[4] != player) continue;
            Ctx c = new Ctx((CardInstance) f[3], player, List.of());
            var filter = (EffectParts.CardFilter) f[2];
            if (a != null && filter.test(c, a) || b != null && filter.test(c, b)) amount = (amount + 1) / 2;
        }
        return amount;
    }

    private void battleDamageTo(int player, int amount, int sourceUid) {
        if (battlerRule(player, EffectParts.RestrictionKind.REFLECT_BATTLE_DAMAGE)) player = DuelState.opponentOf(player);   // Amazoness Swords Woman
        else if (reflecting(player)) player = DuelState.opponentOf(player);                                                  // Dimension Wall
        if (battlerRule(player, EffectParts.RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES)) return;                        // Amazoness Fighter
        if (noBattleDamageForAnyone()) return;                                                  // Dragon Shield
        CardInstance ur = state.card(sourceUid);                                                // Machine Lord Ur
        if (ur != null && player != ur.controller() && restricted(ur, EffectParts.RestrictionKind.OPPONENT_TAKES_NO_DAMAGE_FROM)) return;
        if (damageBlocked(player, state.card(sourceUid), true)) return;                                          // Spirit Barrier
        if (damageToLp(player, false)) { if (amount > 0 && !noBattleDamage[player] && !shruggedOff(player, amount)) changeLp(player, amount); return; }   // Rainbow Life
        if (halvedBattleDamage[player] || halvedBattleTurn[player] == state.turnNumber() || halvedAllDamage[player] == state.turnNumber()) amount /= 2;
        if (pendingAttack != null) amount = halvedForOwn(player, amount, state.card(pendingAttack[0]),
                pendingAttack[1] == Action.DeclareAttack.DIRECT ? null : state.card(pendingAttack[1]));
        if (amount <= 0 || noBattleDamage[player]) return;                 // ex. Kuriboh
        if (nextBattleDamageZero[player] == state.turnNumber()) { nextBattleDamageZero[player] = 0; return; }   // Mistral
        if (pendingAttack != null && sourceUid == pendingAttack[0]
                && restricted(state.card(sourceUid), EffectParts.RestrictionKind.NO_BATTLE_DAMAGE_FROM)) return;   // Tornado Wall
        for (int n = restrictions(state.card(sourceUid), EffectParts.RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT); n > 0; n--) amount /= 2;   // Susa Soldier, Ghostrick Mansion
        if (amount <= 0) return;
        CardInstance src = state.card(sourceUid);                       // Rod of the Mind's Eye
        if (src != null && player != src.controller() && restricted(src, EffectParts.RestrictionKind.BATTLE_DAMAGE_DEALT_IS_1000)) amount = 1000;
        if (src != null && player != src.controller() && pendingAttack != null && pendingAttack[0] == sourceUid      // Dark Scorpion Combination
                && pendingAttack[1] == Action.DeclareAttack.DIRECT && restricted(src, EffectParts.RestrictionKind.DIRECT_ATTACK_DAMAGE_IS_400)) amount = 400;
        if (src != null && player != src.controller() && pendingAttack != null && pendingAttack[0] == sourceUid      // Submarineroid
                && pendingAttack[1] == Action.DeclareAttack.DIRECT && restricted(src, EffectParts.RestrictionKind.DIRECT_ATTACK_DAMAGE_IS_ORIGINAL_ATK)) amount = originalAtk(src);
        if (pendingAttack != null) amount *= battleDamageFactor(player, sourceUid);
        if (shruggedOff(player, amount)) return;                                // Trapeze Magician
        int victim = -1;                                    // monstre du joueur blessé dans ce combat (-1 : attaque directe)
        if (pendingAttack != null) victim = pendingAttack[0] == sourceUid ? pendingAttack[1] : pendingAttack[0];
        if (victim == Action.DeclareAttack.DIRECT) victim = -1;
        CardInstance dealer = state.card(sourceUid);
        amount = firstDamageDoubled(player, amount);
        if (dealer != null && restricted(dealer, EffectParts.RestrictionKind.BATTLE_DAMAGE_IS_EFFECT_DAMAGE))
            events.add(new DuelEvent.EffectDamage(player, amount, sourceUid));    // Gravekeeper's Vassal : dommages d'effet
        else events.add(new DuelEvent.BattleDamage(player, amount, sourceUid, victim));
        if (firstDamageBecomesLp(player)) { changeLp(player, amount); return; }   // Kozmourning
        countBattleDamage(player);
        changeLp(player, -amount);
        if (battlerRule(player, EffectParts.RestrictionKind.SHARED_BATTLE_DAMAGE)) {
            int foe = DuelState.opponentOf(player);
            countBattleDamage(foe);                                           // Heroic Retribution Sword
            events.add(new DuelEvent.BattleDamage(foe, amount, sourceUid, victim));
            changeLp(foe, -amount);
        }
    }

    private boolean firstDamageBecomesLp(int player) {
        var kind = EffectParts.RestrictionKind.FIRST_BATTLE_DAMAGE_BECOMES_LP;
        if (pendingAttack == null) return false;
        for (Object[] f : floatingRestrictions) {
            if (f[1] != kind || (int) f[4] != player || (int) f[0] < state.turnNumber()) continue;
            for (int uid : new int[]{pendingAttack[0], pendingAttack[1]}) {
                CardInstance c = uid == Action.DeclareAttack.DIRECT ? null : state.card(uid);
                if (c == null || c.controller() != player || !((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], player, List.of()), c)) continue;
                floatingRestrictions.removeIf(x -> x[1] == kind && (int) x[4] == player);
                return true;
            }
        }
        return false;
    }

    private final int[] battleDamageTurn = {-1, -1}, battleDamageTimes = {0, 0};   // Don Thousand's Throne

    private void countBattleDamage(int player) {
        if (battleDamageTurn[player] != state.turnNumber()) { battleDamageTurn[player] = state.turnNumber(); battleDamageTimes[player] = 0; }
        battleDamageTimes[player]++;
    }

    private void queueFlipTriggers(CardInstance c) {
        if (flipEffectsNegated(c) || monsterEffectsBlocked(c)) return;   // Royal Command, Judgment of the Pharaoh
        for (EffectDefinition e : effectsOf(c)) {
            if (e.type() != EffectType.FLIP) continue;
            Ctx ctx = new Ctx(c, c.controller(), List.of());
            if (e.targeting().isSatisfiable(ctx) && e.condition().test(ctx))
                pendingTriggers.add(new PendingTrigger(c.uid, e.key(), c.controller()));
        }
        segoc();
    }

    /** Annule les modifications temporaires arrivées à échéance (si la carte est toujours la même sur le Terrain). */
    private void returnControl(List<Object[]> returns) {
        for (Object[] r : List.copyOf(returns)) {
            CardInstance c = (CardInstance) r[0];
            returns.remove(r);
            controlEnded(c);
            int was = c.controller();
            if (c.incarnation() == (int) r[1] && c.zone() == ZoneType.MONSTER_ZONE && state.switchControl(c, (int) r[2]) && was != (int) r[2])
                events.add(new DuelEvent.ControlChanged(c.uid, was, (int) r[2]));
        }
    }

    private final List<Object[]> calculationFinals = new ArrayList<>();   // {uid, ATK fixée d'avant, celle du calcul}

    private void revertTempMods(EffectContext.Until until) {
        if (until == EffectContext.Until.END_OF_DAMAGE_CALCULATION) {
            for (Object[] f : calculationFinals.reversed())
                if (finalAtk.get((Integer) f[0]) == f[2]) {
                    if (f[1] == null) finalAtk.remove((Integer) f[0]); else finalAtk.put((Integer) f[0], (FinalStat) f[1]);
                }
            calculationFinals.clear();
        }
        if (until == EffectContext.Until.END_OF_BATTLE_PHASE) returnControl(battleControlReturns);
        for (Object[] m : List.copyOf(tempMods)) {
            if (m[4] != until || (until == EffectContext.Until.END_OF_NEXT_TURN && (int) m[5] >= state.turnNumber())) continue;
            if (until == EffectContext.Until.NEXT_OWN_STANDBY && ((int) m[6] != state.turnPlayer() || (int) m[5] >= state.turnNumber())) continue;
            tempMods.remove(m);
            CardInstance c = (CardInstance) m[0];
            if (m[2] instanceof int[] entry) c.removeOriginal(entry);   // ATK d'origine remplacée (Amazoness Spellcaster)
            else if (c.zone() == ZoneType.MONSTER_ZONE && c.incarnation() == (Integer) m[1]) c.addStatModifier(-(Integer) m[2], -(Integer) m[3]);
        }
    }

    /**
     * Effets TRIGGER (« Quand… », « Si… ») : pour chaque événement de l'action qui vient d'être traitée, chaque carte
     * (Terrain, Cimetière, bannie…) dont un effet réagit à cet événement le met en attente ; les déclencheurs
     * simultanés sont ensuite ordonnés par SEGOC. Un même effet d'une même carte n'est déclenché qu'une fois par action.
     */
    /** « Once per turn » d'une carte : les effets « groupe#nom » le partagent. */
    private static String softKey(CardInstance c, EffectDefinition e) {
        int hash = e.key().indexOf('#');
        return c.uid + ":" + (hash < 0 ? e.key() : e.key().substring(0, hash));
    }

    private static String hardKey(int player, CardInstance c, EffectDefinition e) {
        int hash = e.key().indexOf('#');   // « groupe#effet » : limite partagée, depuis la main comme depuis le Cimetière (« grave_ »)
        String group = hash < 0 ? e.key() : e.key().substring(0, hash);
        return player + ":" + c.data.id() + ":" + (group.startsWith("grave_") ? group.substring(6) : group);
    }

    /** L'activation du maillon est annulée : elle ne compte plus (« you have activated », « You can only activate 1 per turn »). */
    private void activationNegated(ChainLink link) {
        Object[] oath = oaths.remove(link.number());           // « le tour où vous activez » : levé avec l'activation
        if (oath != null) {
            floatingRestrictions.removeAll((List<?>) oath[0]);
            if (oath[1] != null) noBattlePhaseTurn = (int) oath[1];
        }
        for (int i = activations.size() - 1; i >= 0; i--) {
            var a = activations.get(i);
            if (a.uid() != link.source().uid || a.negated()) continue;
            activations.set(i, new EffectContext.Activation(a.turn(), a.player(), a.uid(), a.card(), a.data(), true));
            break;
        }
        if (link.effect().type() == EffectType.CARD_ACTIVATION && link.effect().hardOncePerTurn())
            hardOptUsed.remove(hardKey(link.controller(), link.source(), link.effect()));
    }

    private final int[] lastSummonTurn = {-1, -1};                      // dernier tour où chaque joueur a Invoqué (Gateway to Dark World)

    private final Map<Integer, int[]> seenLevels = new HashMap<>();     // uid → {incarnation, Niveau}

    /** Ajoute un {@link DuelEvent.LevelIncreased} par monstre face recto dont le Niveau a monté depuis le dernier passage. */
    private List<DuelEvent> withLevelIncreases(List<DuelEvent> happened) {
        List<DuelEvent> out = null;
        for (CardInstance m : state.monstersOnField()) {
            if (!m.isFaceUp()) { seenLevels.remove(m.uid); continue; }
            int level = effectiveLevel(m);
            int[] was = seenLevels.put(m.uid, new int[]{m.incarnation(), level});
            if (was != null && was[0] == m.incarnation() && level > was[1]) {
                if (out == null) out = new ArrayList<>(happened);
                out.add(new DuelEvent.LevelIncreased(m.uid));
            }
        }
        return out == null ? happened : out;
    }

    private void grantMaterialEffects(CardInstance xyz, List<DuelEvent> happened) {
        int n = 0;
        for (CardInstance unit : xyz.overlayUnits())
            // « using this card on the field » : pas un Matériel repris sous l'ancien Xyz (montée de Rang)
            if (!negatedMaterials.contains(unit.uid) && scripts.effectsOf(unit.data.id()).stream().anyMatch(e -> e.key().startsWith(XYZ_GAIN)
                    && (!e.key().startsWith(XYZ_GAIN_THREE) || xyz.overlayUnits().size() >= 3))
                    && happened.stream().noneMatch(e -> e instanceof DuelEvent.CardMoved m && m.uid() == unit.uid && m.from() == ZoneType.OVERLAY))
                gainedEffects.computeIfAbsent(xyz.uid, k -> new ArrayList<>())
                        .add(new long[]{xyz.incarnation(), -1, unit.data.id(), 0, n++});   // 5e case : un effet par Matériel
    }

    /** Préfixe des effets qu'un Matériel donne au monstre Xyz Invoqué avec lui. */
    private static final String XYZ_GAIN = "xyz_gain";
    /** Matériels dont les effets étaient annulés quand ils ont été utilisés : ils ne donnent rien. */
    private final Set<Integer> negatedMaterials = new HashSet<>();
    /** … seulement si le Xyz a été Invoqué avec 3 monstres ou plus (Star Seraphs). */
    private static final String XYZ_GAIN_THREE = "xyz_gain3";

    private void collectTriggers() {
        flushAdditions();
        if (events.isEmpty()) return;
        if (triggerScan >= events.size()) return;
        List<DuelEvent> happened = List.copyOf(events.subList(triggerScan, events.size()));
        triggerScan = events.size();
        sealSummons(happened);
        Set<Integer> occasionSeen = new HashSet<>();
        for (DuelEvent ev : happened)          // Star Drawing : le Xyz gagne les effets « xyz_gain… » de ses Matériels, avant les déclencheurs
            if (ev instanceof DuelEvent.Summoned s && s.type() == SummonType.XYZ && state.card(s.uid()) != null) grantMaterialEffects(state.card(s.uid()), happened);
        for (DuelEvent ev : happened)          // Brisote : relevé même si la carte n'est pas (ou plus) au Cimetière
            if (ev instanceof DuelEvent.CardDestroyed cd && state.card(cd.uid()) != null) {
                CardInstance c = state.card(cd.uid());
                if (c.zone() == ZoneType.GRAVEYARD && c.data.isMonster())          // Raptor's Force : face verso comprise
                    turnDestroyedToGrave.add(new Object[]{c, leftFieldController.getOrDefault(c, c.owner)});
                if (!c.zone().isOnField() && c.data.isMonster() && new Ctx(c, c.owner, List.of()).wasFaceUpWhenItLeftTheField(c))
                    turnFaceUpDestroyed.add(new Object[]{c, leftFieldController.getOrDefault(c, c.owner)});
            }
        for (DuelEvent ev : happened)
            if (ev instanceof DuelEvent.CardDestroyed cd) {                 // Illusion Balloons : l'ancienne instance si la carte est au Deck
                CardInstance c = departed(cd.uid());
                if (c != null && !c.zone().isOnField() && leftFieldZone.get(c) == ZoneType.MONSTER_ZONE)
                    monsterDestroyedTurn[leftFieldController.getOrDefault(c, c.owner)] = state.turnNumber();
            }
        for (DuelEvent ev : happened)
            if (ev instanceof DuelEvent.SentByEffect s && state.card(s.uid()) != null)
                sentByEffect.put(s.uid(), new int[]{state.card(s.uid()).incarnation(), state.turnNumber(), s.byPlayer(), s.from().ordinal()});
            else if (ev instanceof DuelEvent.PositionChanged pc && pc.from() != null && !pc.from().isFaceUp()
                    && pc.position().isFaceUp() && state.card(pc.uid()) != null)
                turnFlips.put(pc.uid(), new int[]{state.card(pc.uid()).incarnation(), state.turnNumber()});
            else if (ev instanceof DuelEvent.CardDestroyed cd && state.card(cd.uid()) != null
                    && state.card(cd.uid()).zone() == ZoneType.GRAVEYARD)
                turnDestroyed.put(cd.uid(), new int[]{state.card(cd.uid()).incarnation(), state.turnNumber()});
            else if (ev instanceof DuelEvent.CardMoved mv && mv.to() == ZoneType.GRAVEYARD && mv.from() != ZoneType.MONSTER_ZONE && state.card(mv.uid()) != null)
                turnOtherGraves.put(mv.uid(), new int[]{state.card(mv.uid()).incarnation(), state.turnNumber()});
            else if (ev instanceof DuelEvent.CardMoved mv && mv.from() == ZoneType.MONSTER_ZONE && mv.to() == ZoneType.GRAVEYARD
                    && state.card(mv.uid()) != null)
                turnMonsterGraves.put(mv.uid(), new int[]{state.card(mv.uid()).incarnation(), state.turnNumber(),
                        leftFieldController.getOrDefault(state.card(mv.uid()), state.card(mv.uid()).owner), state.card(mv.uid()).owner});
            else if (ev instanceof DuelEvent.MonsterSet ms) noteArrival(ms.uid());
            else if (ev instanceof DuelEvent.SpellTrapSet ss) noteArrival(ss.uid());
            else if (ev instanceof DuelEvent.Summoned s && state.card(s.uid()) != null) {
                if (s.type() != SummonType.FLIP) {
                    noteArrival(s.uid());
                    normalOrSpecialTurn.put(s.uid(), state.turnNumber());
                }
                turnSummons.put(s.uid(), new int[]{state.card(s.uid()).incarnation(), state.turnNumber(), s.type().isSpecial() ? 1 : 0, s.type().ordinal()});
                if (s.type().isSpecial()) specialIncarnations.put(s.uid(), state.card(s.uid()).incarnation());
                lastSummonTurn[s.player()] = state.turnNumber();
                countSummon(s.player());
                if (s.type().isSpecial()) specialSummons.add(new Object[]{state.turnNumber(), s.player(), state.card(s.uid()).data, s.type()});
                if (successTurn[s.player()] != state.turnNumber()) { successTurn[s.player()] = state.turnNumber(); successCount[s.player()] = 0; occasionCount[s.player()] = 0; }
                successCount[s.player()]++;
                if (occasionSeen.add(s.player())) occasionCount[s.player()]++;
                if (s.type().isSpecial()) specialSummonTurn[s.player()] = state.turnNumber();
                if (s.type().isSpecial() && s.type() != SummonType.PENDULUM) nonPendulumTurn[s.player()] = state.turnNumber();
                if (s.type().isSpecial()) {
                    Object[] from = arrivedFrom.get(s.uid());
                    specialSummonData.add(new Object[]{state.turnNumber(), s.player(), state.card(s.uid())});
                    if (from != null && from[0] == ZoneType.EXTRA_DECK) extraSummoned.put(s.uid(), state.card(s.uid()).incarnation());
                    if (from != null && from[0] == ZoneType.DECK) deckSummoned.put(s.uid(), state.card(s.uid()).incarnation());
                    specialSummonOrigins.add(new int[]{state.turnNumber(), s.player(), s.uid(), from != null && from[0] == ZoneType.EXTRA_DECK ? 0 : 1,
                            summonedRace(s.uid()), attributeMask(s.uid())});
                }
                Object[] origin = arrivedFrom.get(s.uid());
                if (s.type().isSpecial() && origin != null && (origin[0] == ZoneType.DECK || origin[0] == ZoneType.EXTRA_DECK))
                    deckSummonTurn[s.player()] = state.turnNumber();
                if (s.type().isSpecial() && s.type() != SummonType.XYZ) nonXyzSummonTurn[s.player()] = state.turnNumber();
                if (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE) {
                    normalSummonCount[s.player()]++;
                    normalSummonNames.merge(s.player() + ":" + state.turnNumber() + ":" + state.card(s.uid()).data.name(), 1, Integer::sum);
                }
            }
            else if (ev instanceof DuelEvent.SummonNegated n && state.card(n.uid()) != null) {
                negatedSummons.add(n.uid());
                countSummon(state.card(n.uid()).controller());
            }
            else if (ev instanceof DuelEvent.CardDiscarded d && state.card(d.uid()) != null) {
                CardInstance c = state.card(d.uid());                    // défausse : Type imprimé (référence EDOPro)
                turnTributesAndDiscards.add(new int[]{state.turnNumber(), d.player(), c.data.isMonster() ? c.data.monster().race().ordinal() : -1, 0});
            }
        runDestructionWatches(happened);
        runEventWatches(happened);
        // observateurs sans chaîne (Great Dezard, Mucus Yolk) : cartes face recto sur le Terrain, non annulées ; aussi celles
        // qui viennent d'aller du Terrain au Cimetière, pour les observateurs qui le demandent (Different Dimension Gate)
        Set<Integer> justToGrave = new HashSet<>(), handToGrave = new HashSet<>(), justLeft = new HashSet<>();
        for (DuelEvent ev : happened)
            if (ev instanceof DuelEvent.CardMoved m && m.from().isOnField() && !m.to().isOnField()) justLeft.add(m.uid());
        for (DuelEvent ev : happened)
            if (ev instanceof DuelEvent.CardMoved m && m.to() == ZoneType.GRAVEYARD) {
                if (m.from().isOnField()) justToGrave.add(m.uid());
                else if (m.from() == ZoneType.HAND) handToGrave.add(m.uid());
            }
        for (CardInstance c : List.copyOf(state.allCards())) {
            boolean fromHand = c.zone() == ZoneType.GRAVEYARD && handToGrave.contains(c.uid);
            boolean inGrave = fromHand || c.zone() == ZoneType.GRAVEYARD && justToGrave.contains(c.uid);
            boolean left = !c.zone().isOnField() && justLeft.contains(c.uid);
            if (!inGrave && !left && (!c.zone().isOnField() || !c.isFaceUp())) continue;
            boolean negated = !inGrave && !left && effectsNegated(c);
            for (EffectDefinition e : effectsOf(c)) {
                if (e.listener() == null || negated && !e.listener().evenIfNegated()) continue;
                if (left && !e.listener().alsoJustLeftField() && !(inGrave && e.listener().alsoJustSentToGraveyard())) continue;
                if (!left && inGrave && !(fromHand ? e.listener().alsoSentFromHand() : e.listener().alsoJustSentToGraveyard())) continue;
                Ctx ctx = new Ctx(c, c.controller(), List.of());
                List<DuelEvent> batch = happened;
                asEffectOf(ctx.controller, () -> e.listener().onAll(ctx, batch));
            }
        }
        happened = withLevelIncreases(happened);
        Set<String> queued = new HashSet<>();
        for (PendingTrigger t : pendingTriggers) queued.add(t.uid() + ":" + t.key());
        boolean added = false;
        happening = happened;
        Set<Integer> justToDeck = new HashSet<>();                     // Serpentine Princess : renvoyée dans le Deck
        for (DuelEvent ev : happened) if (ev instanceof DuelEvent.CardMoved m && m.to() == ZoneType.DECK) justToDeck.add(m.uid());
        for (CardInstance c : state.allCards()) {
            if (c.zone() == ZoneType.DECK && !justToDeck.contains(c.uid)
                    && !hasOwnRule(c, EffectParts.RestrictionKind.TRIGGERS_FROM_DECK)) continue;                  // Theinen
            for (EffectDefinition e : effectsOf(c)) {
                if (e.type() != EffectType.TRIGGER || e.triggerWhen() == null) continue;
                if (!queued.isEmpty() && queued.contains(c.uid + ":" + e.key())) continue;   // chaîne construite seulement si utile (fuzz)
                if (effectsNegated(c) || flipEffectsNegated(c) || prohibited(c) || monsterEffectsBlocked(c)) continue;  // ex. Piège Continu sous Jinzo ; carte interdite (Prohibition)
                if (nameLocked(c.controller(), c)) continue;                                               // Vulcan the Divine : déclencheurs aussi
                if ((c.data.isSpell() || c.data.isTrap()) && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_ACTIVATED)) continue;   // Wattgiraffe / Wattfox : déclencheurs aussi
                if (e.oncePerTurn() && softOptUsed.contains(softKey(c, e))) continue;
                if (e.hardOncePerTurn() && hardOptUsed.contains(hardKey(c.controller(), c, e))) continue;
                Ctx ctx = new Ctx(c, c.controller(), List.of());
                int who = c.controller();
                boolean fired = false;
                int summonedBy = -1;
                if (!normalSummonTriggers.isEmpty()) normalSummonTriggers.remove(c.uid + ":" + e.key());
                if (!specialSummonTriggers.isEmpty()) specialSummonTriggers.remove(c.uid + ":" + e.key());
                for (int i = 0; i < happened.size() && !fired; i++) {
                    if (happened.get(i) instanceof DuelEvent.Summoned q && silencedSummons.contains(q.uid()) && q.uid() != c.uid) continue;
                    if (e.optional() && happened.get(i) instanceof DuelEvent.Summoned w && state.card(w.uid()) != null
                            && wallAgainst(state.card(w.uid()), c.controller())) continue;          // Spell Wall
                    if (silencedFlipSummons.contains(c.uid) && (happened.get(i) instanceof DuelEvent.Summoned s && s.uid() == c.uid
                            || happened.get(i) instanceof DuelEvent.PositionChanged p && p.uid() == c.uid)) continue;
                    fired = e.triggerWhen().test(ctx, happened.get(i)) && !(e.optional() && e.canMissTiming() && missedTiming(happened, i, triggerScan - happened.size()));
                    if (fired) who = e.triggerWhen().player(ctx, happened.get(i));     // Harpies' Hunting Ground : le joueur qui a Invoqué
                    if (fired && happened.get(i) instanceof DuelEvent.Summoned s) summonedBy = s.uid();
                    if (fired && happened.get(i) instanceof DuelEvent.Summoned s           // By Order of the Emperor
                            && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE)) normalSummonTriggers.add(c.uid + ":" + e.key());
                    if (fired && happened.get(i) instanceof DuelEvent.Summoned s && s.type() != SummonType.NORMAL
                            && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP) specialSummonTriggers.add(c.uid + ":" + e.key());
                }
                if (who != c.controller()) ctx = new Ctx(c, who, List.of());
                if (muted(who)) continue;   // Kogarashi, Star Eater
                if (!fired || searchForbidden(c, e) || !e.condition().test(ctx) || !e.targeting().isSatisfiable(ctx) || !payable(e, ctx)) continue;   // coût impayable : pas d'activation
                PendingTrigger pt = new PendingTrigger(c.uid, e.key(), who);
                pendingTriggers.add(pt);
                if (summonedBy >= 0) summonTriggers.put(pt, summonedBy); else summonTriggers.remove(pt);
                queued.add(c.uid + ":" + e.key());
                added = true;
            }
        }
        happening = null;
        silencedFlipSummons.clear();
        silencedSummons.clear();
        if (added) {
            recentEvents = happened;
            segoc();
        }
        // une destruction faite par un observateur (Scrap Shark) déclenche aussi
        if (!state.isOver() && events.subList(triggerScan, events.size()).stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed))
            collectTriggers();
    }

    /**
     * « Quand …, vous pouvez … » : l'événement doit être la DERNIÈRE chose qui vient de se passer. Moment manqué si,
     * ensuite, un effet a été activé (l'événement était un coût), un monstre a été Invoqué (Sacrifice pour une
     * Invocation) ou un autre maillon de la même chaîne s'est résolu. « Si … » ne manque jamais son moment.
     */
    private boolean missedTiming(List<DuelEvent> happened, int index, int base) {
        int resolvedAfter = 0;
        Integer nextBreak = stepBreaks.higher(base + index);      // « A, then B » : B (étape suivante) fait manquer le moment de A
        for (int j = index + 1; j < happened.size(); j++) {
            DuelEvent ev = happened.get(j);
            if (ev instanceof DuelEvent.ChainLinkResolved) nextBreak = null;     // l'étape B s'arrête avec la résolution du maillon
            else if (nextBreak != null && base + j >= nextBreak) return true;
            if (ev instanceof DuelEvent.ChainLinkAdded || ev instanceof DuelEvent.Summoned) return true;
            // le 1er « maillon résolu » est celui de l'effet qui a causé l'événement ; un 2e = autre chose s'est passé après
            if (ev instanceof DuelEvent.ChainLinkResolved r && !r.fizzled() && ++resolvedAfter > 1) return true;
        }
        return false;
    }

    /**
     * SEGOC (déclencheurs simultanés) : effets obligatoires du joueur du tour, puis ses effets optionnels,
     * puis obligatoires puis optionnels de l'adversaire — dans cet ordre sur la chaîne (le dernier se résout en premier).
     * Le tri est stable : à catégorie égale, l'ordre d'apparition est conservé.
     */
    private void segoc() {
        List<PendingTrigger> sorted = new ArrayList<>(pendingTriggers);
        sorted.sort(java.util.Comparator
                .comparingInt((PendingTrigger t) -> t.player() == state.turnPlayer() ? 0 : 1)
                .thenComparingInt(t -> effect(state.card(t.uid()), t.key()).optional() ? 1 : 0));
        pendingTriggers.clear();
        pendingTriggers.addAll(sorted);
    }

    // ---------------------------------------------------------------- phases & tours

    private String nextPhase(int player) {
        if (player != state.turnPlayer()) return E_NOT_YOUR_TURN;
        if (!state.chain().isEmpty() || responseWindow != null || pendingAttack != null || !pendingTriggers.isEmpty()
                || discardPending >= 0)
            return E_CHAIN_OPEN;
        switch (state.phase()) {
            case MAIN1 -> {
                if (state.turnNumber() == 1 || noBattlePhaseTurn == state.turnNumber() || battlePhaseBarred()   // Thunder of Ruler, D.D. Borderline
                        || skippedPhases.remove(player + ":" + Phase.BATTLE)) endTurn();   // Great Long Nose
                else {
                    setPhase(Phase.BATTLE, BattleStep.START);
                    if (!openWindow("battle_start", state.turnPlayer(), Flow.BATTLE_START))
                        setPhase(Phase.BATTLE, BattleStep.BATTLE);
                }
            }
            case BATTLE -> {
                if (state.battleStep() == BattleStep.BATTLE && askForcedAttack(player)) return null;   // Diffusion Wave-Motion
                setPhase(Phase.BATTLE, BattleStep.END);
                if (!openWindow("battle_end", state.turnPlayer(), Flow.BATTLE_END)) leaveBattlePhase();
            }
            case MAIN2 -> endTurn();
            default -> { return E_WRONG_PHASE; }
        }
        return null;
    }

    private int pendingForcedAttacker = -1;                       // monstre qui doit attaquer : sa cible est demandée

    /**
     * Un monstre qui doit attaquer (MUST_ATTACK) peut encore attaquer un monstre adverse : au lieu de finir la Battle
     * Phase, son joueur choisit la cible de cette attaque obligatoire.
     */
    private boolean askForcedAttack(int player) {
        for (CardInstance atk : state.player(player).monsters()) {
            if (atk.position() != BattlePosition.FACE_UP_ATTACK || atk.attacksThisTurn() >= attacksAllowed(atk) && atk.uid != replayAttacker
                    || !restricted(atk, EffectParts.RestrictionKind.MUST_ATTACK)) continue;
            List<CardInstance> legal = state.player(DuelState.opponentOf(player)).monsters().stream()
                    .filter(m -> attackError(player, atk, m.uid) == null).toList();
            if (legal.isEmpty()) {                              // EDOPro MUST_ATTACK : seule l'attaque directe reste, elle est imposée
                if (attackError(player, atk, Action.DeclareAttack.DIRECT) == null
                        && declareAttack(player, atk.uid, Action.DeclareAttack.DIRECT) == null) return true;
                continue;
            }
            pendingForcedAttacker = atk.uid;
            pendingSelect = new PendingDecision.SelectCards(player, "ygocraft.select.must_attack", legal.stream().map(m -> m.uid).toList(),
                    legal.stream().map(m -> m.isFaceUp() ? m.data.id() : 0L).toList(), 1, 1);
            return true;
        }
        return false;
    }

    private boolean mainPhase1Untouched = true;                  // Cold Wave : « at the start of Main Phase 1 »
    private int spellTrapLockPlayer = -1, spellTrapLockTurn = -1; // Cold Wave : jusqu'au prochain tour de ce joueur
    private final List<Object[]> standbyReturns = new ArrayList<>(); // {carte, incarnation, joueur, Standby restantes}
    private final List<Object[]> specialSummons = new ArrayList<>(); // {tour, joueur, CardData}
    private final Map<Integer, int[]> turnSummons = new HashMap<>(); // uid → {incarnation, tour, 1 si Spéciale}
    private final Map<DuelEvent, int[]> fieldToHand = new java.util.IdentityHashMap<>(); // → {auteur de l'effet, ancien contrôleur}
    private final Set<DuelEvent> effectDraws = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private final int[] effectDrawTurn = {-1, -1}, effectDrawCount = new int[2];   // pioches par effet du tour (Greed)

    private boolean spellTrapsLocked() {
        return spellTrapLockPlayer >= 0 && !(state.turnPlayer() == spellTrapLockPlayer && state.turnNumber() > spellTrapLockTurn);
    }

    /**
     * Comptes de tours en cours (Pyro Clock of Destiny) : {carte qui compte (montrée au joueur), avance d'un tour}. Seules
     * les cartes qui comptent des tours s'y trouvent (référence EDOPro) : Swords of Revealing Light, Lightforce Sword,
     * Steel Scorpion. Avancer un compte jusqu'à son terme applique l'effet tout de suite.
     */
    private List<Object[]> turnCounts() {
        List<Object[]> out = new ArrayList<>();
        for (Map.Entry<Integer, Integer> en : lingering.entrySet()) {
            CardInstance c = state.card(en.getKey());
            if (c == null || !c.zone().isOnField() || en.getValue() >= SCRIPT_HELD) continue;   // retirée par son script (DDC)
            int uid = en.getKey();
            out.add(new Object[]{c, (Runnable) () -> {
                int left = lingering.get(uid) - 1;
                if (left > 0) { lingering.put(uid, left); return; }
                lingering.remove(uid);
                events.add(new DuelEvent.CardDestroyed(c.uid, false));
                graveByEffect(c);
            }});
        }
        for (Object[] r : standbyReturns) {
            // un monstre qui bannit « jusqu'à votre Standby » (PSY-Framelord Omega) ne compte pas de tours
            if (r.length < 5 || r[4] == null || ((CardInstance) r[4]).data.isMonster()) continue;
            out.add(new Object[]{r[4], (Runnable) () -> {
                r[3] = (int) r[3] - 1;
                if ((int) r[3] > 0) return;
                standbyReturns.remove(r);
                CardInstance c = (CardInstance) r[0];
                if (c.incarnation() == (int) r[1]) moveBackByEffect(c, ZoneType.HAND, -1);
            }});
        }
        for (Object[] d : delayedDestroy) {
            if (d.length < 5 || !(boolean) d[4] || d[3] == null) continue;
            out.add(new Object[]{d[3], (Runnable) () -> {
                d[2] = (int) d[2] - 2;                               // un tour adverse de moins
                if ((int) d[2] >= state.turnNumber()) return;
                delayedDestroy.remove(d);
                CardInstance c = (CardInstance) d[0];
                if (c.incarnation() == (int) d[1] && c.zone().isOnField()) {
                    noteDestroyer(c, (CardInstance) d[3]);
                    events.add(new DuelEvent.CardDestroyed(c.uid, false));
                    graveByEffect(c);
                }
            }});
        }
        for (Object[] h : phaseHooks) {                                  // Final Countdown (EDOPro : avancée par Pyro Clock)
            if (!"turn_end".equals(h[1])) continue;
            out.add(new Object[]{h[2], (Runnable) () -> {
                h[0] = (int) h[0] - 1;
                if ((int) h[0] >= state.turnNumber()) return;
                phaseHooks.remove(h);
                asEffectOf((int) h[3], () -> ((EffectParts.Resolution) h[4]).resolve(new Ctx((CardInstance) h[2], (int) h[3], List.of())));
            }});
        }
        return out;
    }

    /** Lightforce Sword : cartes qui reviennent dans la main à la n-ième Standby Phase d'un joueur. */
    private void returnCardsAtStandby() {
        for (Object[] r : List.copyOf(standbyReturns)) {
            if ((int) r[2] != state.turnPlayer()) continue;
            r[3] = (int) r[3] - 1;
            if ((int) r[3] > 0) continue;
            standbyReturns.remove(r);
            CardInstance c = (CardInstance) r[0];
            if (c.incarnation() == (int) r[1]) moveBackByEffect(c, ZoneType.HAND, -1);
        }
    }

    private void setPhase(Phase p, BattleStep step) {
        if (p == Phase.MAIN1) mainPhase1Untouched = true;
        if (p != Phase.BATTLE || step == BattleStep.START) { battleAttackers.clear(); directDeclarations.clear(); phaseBattlers.clear(); }
        if (p != Phase.BATTLE) revertTempMods(EffectContext.Until.END_OF_BATTLE_PHASE);
        state.setDamageTiming(null);                            // fin de la Battle Phase pendant la Damage Step
        if (p == Phase.BATTLE && state.phase() != Phase.BATTLE) battlePhaseLosses = battleLosses.size();
        if (p == Phase.BATTLE) battlePhaseTurn = state.turnNumber();
        state.setPhase(p);
        state.setBattleStep(step);
        if (step != BattleStep.BATTLE) replayAttacker = -1;     // le rejeu ne survit pas à un changement d'étape
        events.add(new DuelEvent.PhaseChanged(p, step, null));
        if (p == Phase.BATTLE && step == BattleStep.START) runPhaseHooks("battle_start");
        if ((p == Phase.BATTLE && step == BattleStep.END) || p == Phase.MAIN2 || p == Phase.END) {
            if (resolving == null) runPhaseHooks("battle_end");
            else battleEndDue = true;          // Negate Attack : pas au milieu de sa résolution (Miracle Flipper), à la fin de la chaîne
        }
        if (p == Phase.END) {
            state.monstersOnField().forEach(c -> c.endCopy(state.turnNumber()));   // Neo-Spacian Dark Panther, CXyz Barian Hope
            for (int i = 0; i < 2; i++) if (state.player(i).fieldZone() != null) state.player(i).fieldZone().endCopy();   // Pseudo Space
            runPhaseHooks("end_phase");
        }
        if (p != Phase.BATTLE || step == BattleStep.END)                       // Magical Hats : fin de la Battle Phase
            for (CardInstance hat : state.monstersOnField())
                if (hat.isDisguised() && !hat.isTrapMonster() && hat.data.monster().race() == null) {   // seuls les « chapeaux » n'ont pas de Type
                    events.add(new DuelEvent.CardDestroyed(hat.uid, false));
                    moveCard(hat, ZoneType.GRAVEYARD, -1);
                }
    }

    /** Phases à sauter (« joueur:PHASE », ex. Time Seal) et tours à sauter (joueur, ex. Gamble), consommés une fois. */
    private final List<String> skippedPhases = new ArrayList<>();      // une entrée par phase à sauter (Reckless Greed : 2 fois)
    private final Set<Integer> skippedTurns = new HashSet<>();
    private final Map<Integer, Integer> selfDestroyed = new HashMap<>();     // uid → tour où sa propre règle l'a détruite (Cloudian)
    private final Map<Integer, Integer> selfDestroyedAs = new HashMap<>();   // uid → incarnation après cette destruction
    private final List<int[]> summonBans = new ArrayList<>();   // {joueur, 1er tour, dernier tour, Pose interdite, Flip interdit} (Spell Gear, Tour of Doom)

    private boolean normalSummonBanned(int player, boolean set, boolean flip) {
        for (int[] b : summonBans)
            if (b[0] == player && state.turnNumber() >= b[1] && state.turnNumber() <= b[2] && (!set || b[3] == 1) && (!flip || b[4] == 1)) return true;
        return false;
    }
    private final int[][] summonsThisTurn = new int[2][2];   // {tour, nombre d'Invocations}

    private final int[] successTurn = new int[2], successCount = new int[2], occasionCount = new int[2];   // Invocations réussies (Trifortressops)

    private void countSummon(int player) {
        if (summonsThisTurn[player][0] != state.turnNumber()) summonsThisTurn[player] = new int[]{state.turnNumber(), 0};
        summonsThisTurn[player][1]++;
    }

    /** Monstres détruits au combat ce tour-ci, par monstre vainqueur (uid → uids des victimes). */
    private final Map<Integer, List<Integer>> battleKills = new HashMap<>();
    /** Monstres envoyés au Cimetière par une destruction au combat : uid → {incarnation au Cimetière, position au combat}. */
    private final Map<Integer, int[]> battleGraves = new HashMap<>();

    /** {monstre, contrôleur} de chaque monstre détruit au combat ce tour-ci, où qu'il soit maintenant (Human-Wave Tactics). */
    private final List<Object[]> battleLosses = new ArrayList<>();
    private int battlePhaseLosses;                                     // taille de battleLosses au début de la Battle Phase
    private final List<List<CardData>> tributedForSummon = List.of(new ArrayList<>(), new ArrayList<>());
    private final int[] tributeSummonMaterials = new int[2];           // monstres Sacrifiés ce tour pour Invoquer / Poser (Advance Zone)
    private final List<Object[]> turnFaceUpDestroyed = new ArrayList<>();   // {CardData, contrôleur}
    private final List<Object[]> turnDestroyedToGrave = new ArrayList<>();  // {CardInstance, contrôleur} : ce tour

    private CardInstance departed(int uid) {
        CardInstance c = state.card(uid);
        return c != null ? c : leftFieldZone.keySet().stream().filter(x -> x.uid == uid).findFirst().orElse(null);
    }

    private final Map<Integer, int[]> ownAtkGains = new HashMap<>();   // uid → {incarnation, ATK gagnée par son propre effet}

    /** Effets annulés : l'ATK gagnée par son propre effet est perdue (après une éventuelle ATK imposée pour un temps). */
    private void loseOwnGains() {
        ownAtkGains.entrySet().removeIf(en -> {
            CardInstance c = state.card(en.getKey());
            if (c == null || c.incarnation() != en.getValue()[0]) return true;
            if (!effectsNegated(c) || finalStat(c, true) != null) return false;
            c.addStatModifier(-en.getValue()[1], 0);
            return true;
        });
    }

    private final int[] monsterDestroyedTurn = new int[2];             // dernier tour où ce joueur a perdu un monstre par destruction

    private void startTurn(int player) {
        battleKills.clear();
        battleLosses.clear();
        battlePhaseLosses = 0;
        turnFaceUpDestroyed.clear();
        turnDestroyedToGrave.clear();
        java.util.Arrays.fill(tributeSummonMaterials, 0);
        tributedForSummon.forEach(List::clear);
        attackedTargets.clear();
        if (skippedTurns.remove(player)) {                    // « skip your next turn » : l'adversaire rejoue
            events.add(new DuelEvent.TurnSkipped(player));
            player = DuelState.opponentOf(player);
        }
        revertTempMods(EffectContext.Until.END_OF_TURN);
        revertTempMods(EffectContext.Until.END_OF_NEXT_TURN);
        // 2v2 : le partenaire devient le Duelliste actif de son camp (sauf au tout premier tour du camp)
        if (tag && campTurns[player]++ > 0) state.setActiveSeat(player, 1 - state.player(player).activeSeat());
        if (state.turnNumber() > 0) lpPaidLastOwnTurn[state.turnPlayer()] = lpPaidThisTurn[state.turnPlayer()];
        lpPaidThisTurn[0] = lpPaidThisTurn[1] = 0;
        floatingRestrictions.removeIf(f -> (int) f[0] < state.turnNumber() + 1);
        state.startNewTurn(player);
        softOptUsed.clear();
        state.allCards().forEach(c -> c.setNameOverride(null));       // Elemental HERO Prisma
        permanentNames.forEach((uid, n) -> {                         // The Tyrant Neptune
            CardInstance c = state.card(uid);
            if (c != null && c.incarnation() == (int) n[0] && (n.length < 3 || (int) n[2] >= state.turnNumber())) c.setNameOverride((String) n[1]);
        });
        hardOptUsed.clear();
        lockedNames.clear();
        replayAttacker = -1;
        events.add(new DuelEvent.TurnStarted(state.turnNumber(), player));
        for (int[] l : summonLocks)                                       // Non Aggression Area : « durant son prochain tour »
            if (l[0] == player && l[2] < 0 && state.turnNumber() > l[1]) l[2] = state.turnNumber();
        summonLocks.removeIf(l -> l[2] >= 0 && l[2] < state.turnNumber());
        if (skippedPhases.remove(player + ":" + Phase.DRAW)) {      // « Skip the Draw Phase » : ni pioche ni fenêtre
            enterStandbyPhase();
            return;
        }
        setPhase(Phase.DRAW, null);
        normalDrawPending = !(state.turnNumber() == 1 && !config.firstPlayerDraws());
        // avant la pioche : effets « au lieu de piocher » (Freed the Matchless General) ; une fenêtre seulement s'il y en a
        if (normalDrawPending) {
            if (!runPreDrawHooks(player)) return;                        // question en attente (Maharaghi) : reprise par select()
            if (preDrawTriggers(player)) return;
        }
        normalDraw();
    }

    /**
     * Effets d'avant-pioche appliqués sans chaîne (Hino-Kagu-Tsuchi, Maharaghi). Faux si l'un d'eux attend une réponse du
     * joueur : il est rejoué avec ses réponses (comme un maillon) quand {@link #select} les reçoit.
     */
    private boolean runPreDrawHooks(int player) {
        for (Object[] d : List.copyOf(drawPhaseEffects)) {
            if ((int) d[0] != player || (int) d[1] >= state.turnNumber() || !(d[3] instanceof EffectParts.Resolution r)) continue;
            try {
                r.resolve(new Ctx((CardInstance) d[2], (int) d[4], List.of(), hookAnswers));
            } catch (NeedSelection n) {
                pendingSelect = n.request;
                pendingHook = true;
                return false;
            }
            drawPhaseEffects.remove(d);
            hookAnswers.clear();
        }
        return true;
    }

    /** {source, contrôleur, action} : voir {@link EffectContext#applyOutsideChain}. */
    private final List<Object[]> laterEffects = new ArrayList<>();
    private final List<List<Integer>> laterAnswers = new ArrayList<>();
    private PendingDecision.SelectCards laterQuestion;

    /** Applique les effets hors chaîne en attente, sauf si une autre question est posée ; vrai si au moins un a été appliqué. */
    private boolean runLaterEffects() {
        boolean done = false;
        while (!laterEffects.isEmpty() && pendingSelect == null && !state.isOver()) {
            Object[] l = laterEffects.getFirst();
            try {
                ((EffectParts.Resolution) l[2]).resolve(new Ctx((CardInstance) l[0], (int) l[1], List.of(), laterAnswers));
            } catch (NeedSelection n) {
                pendingSelect = laterQuestion = n.request;
                return done;
            }
            laterEffects.removeFirst();
            laterAnswers.clear();
            done = true;
        }
        return done;
    }

    private boolean pendingHook;                                         // effet d'avant-pioche suspendu sur une question
    private final List<List<Integer>> hookAnswers = new ArrayList<>();

    /** Déclencheurs d'avant-pioche (chaîne) ; vrai si une fenêtre s'est ouverte. */
    private boolean preDrawTriggers(int player) {
        recentEvents = List.copyOf(events);
        collectTriggers();
        boolean scheduled = false;
        for (Object[] d : List.copyOf(drawPhaseEffects)) {
            if ((int) d[0] != player || (int) d[1] >= state.turnNumber()) continue;
            drawPhaseEffects.remove(d);
            pendingTriggers.add(new PendingTrigger(((CardInstance) d[2]).uid, (String) d[3], (int) d[4]));
            scheduled = true;
        }
        if (scheduled) segoc();
        if (pendingTriggers.isEmpty()) return false;
        responseWindow = "pre_draw";
        windowPassesNeeded = 2;
        flow = Flow.PRE_DRAW;
        return true;
    }

    /** Pioche normale de la Draw Phase (si elle n'a pas été remplacée), puis fenêtre de la Draw Phase. */
    private void normalDraw() {
        int player = state.turnPlayer();
        boolean drawNow = normalDrawPending;
        normalDrawPending = false;
        if (drawNow && !draw(player)) return;
        if (drawNow && !state.isOver() && controllerRule(player, EffectParts.RestrictionKind.NORMAL_DRAW_TWO) && !draw(player)) return;
        if (state.isOver()) return;
        if (openWindow("draw_phase", player, Flow.DRAW)) return;
        enterStandbyPhase();
    }

    private void enterStandbyPhase() {
        if (skippedPhases.remove(state.turnPlayer() + ":" + Phase.STANDBY)) { enterMainPhase1(); return; }
        setPhase(Phase.STANDBY, null);
        revertTempMods(EffectContext.Until.NEXT_OWN_STANDBY);
        returnCardsAtStandby();
        returnMonstersAtStandby();
        if (openWindow("standby_phase", state.turnPlayer(), Flow.STANDBY)) return;
        enterMainPhase1();
    }

    /** Main Phase 1, sauf si elle est sautée (Timeater) : Battle Phase directement (ou End Phase sans Battle Phase). */
    private void enterMainPhase1() {
        int tp = state.turnPlayer();
        if (!skippedPhases.remove(tp + ":" + Phase.MAIN1)) { setPhase(Phase.MAIN1, null); return; }
        if (state.turnNumber() == 1 || noBattlePhaseTurn == state.turnNumber() || battlePhaseBarred()
                || skippedPhases.remove(tp + ":" + Phase.BATTLE)) { endTurn(); return; }
        setPhase(Phase.BATTLE, BattleStep.START);
        if (!openWindow("battle_start", tp, Flow.BATTLE_START)) setPhase(Phase.BATTLE, BattleStep.BATTLE);
    }

    private void endTurn() {
        setPhase(Phase.END, null);
        if (state.isOver()) return;                                     // Last Turn : duel décidé au début de l'End Phase
        boolean duty = queueEndPhaseDuties();
        runLaterEffects();                                              // effet différé qui pose une question (Memory of an Adversary)
        // la End Phase reprend après la réponse (submit) ; de même après un entretien, pour ramasser ce qu'il déclenche
        if (pendingSelect != null || duty) { endPhaseHeld = true; return; }
        openEndPhaseWindow();
    }

    private boolean endPhaseHeld;

    /** Aerial Recharge : chaque carte face recto avec un {@link EffectParts.EndPhaseDuty} doit son entretien. */
    private boolean queueEndPhaseDuties() {
        boolean queued = false;
        for (CardInstance c : List.copyOf(state.allCards())) {
            if (!c.zone().isOnField() || !c.isFaceUp()) continue;
            for (EffectDefinition e : effectsOf(c))
                if (e.listener() instanceof EffectParts.EndPhaseDuty d) {
                    int incarnation = c.incarnation();
                    queued |= laterEffects.add(new Object[]{c, c.controller(), (EffectParts.Resolution) ctx -> {
                        if (c.zone().isOnField() && c.incarnation() == incarnation) d.duty().resolve(ctx);
                    }});
                }
        }
        for (Object[] t : List.copyOf(endPhaseTriggers)) {            // effets différés qui font une chaîne (Bujincident)
            if ((int) t[0] > state.turnNumber()) continue;
            endPhaseTriggers.remove(t);
            if ((int) t[0] != state.turnNumber()) continue;
            CardInstance c = (CardInstance) t[1];
            int who = (int) t[3];
            for (String key : (String[]) t[2]) {                      // la 1re clé qui a ses cibles
                EffectDefinition e = effect(c, key);
                if (!e.targeting().isSatisfiable(new Ctx(c, who, List.of()))) continue;
                pendingTriggers.add(new PendingTrigger(c.uid, key, who));
                queued = true;
                break;
            }
        }
        if (queued && !pendingTriggers.isEmpty()) segoc();
        return queued;
    }

    private final List<Object[]> endPhaseTriggers = new ArrayList<>();        // {tour, carte, clés, contrôleur}

    private void openEndPhaseWindow() {
        if (openWindow("end_phase", state.turnPlayer(), Flow.END_PHASE)) return;
        finishEndPhase();
    }

    /** Fin de la End Phase : limite de main (le joueur choisit quoi défausser), puis tour suivant. */
    private void finishEndPhase() {
        int tp = state.turnPlayer();
        runPhaseHooks("end_phase");                             // prévus PENDANT l'End Phase (Super Rejuvenation, EDOPro)
        returnAtOpponentEndPhase(tp);
        for (Object[] b : borrowed) {                           // Graverobber : pas jouée (en main ou Posée), au Cimetière
            CardInstance c = (CardInstance) b[0];
            if (c.incarnation() == (int) b[1]) moveCard(c, ZoneType.GRAVEYARD, -1);
        }
        borrowed.clear();
        for (Object[] r : endOfTurnReturns) {                   // Return of the Doomed
            CardInstance c = (CardInstance) r[0];
            if (c.incarnation() == (int) r[1]) moveBackByEffect(c, ZoneType.HAND, -1);
        }
        endOfTurnReturns.clear();
        // « jusqu'à la End Phase » : le contrôle revient ; destructions différées prévues pour ce tour
        returnControl(controlReturns);
        for (Object[] d : List.copyOf(delayedDestroy)) {
            if ((int) d[2] > state.turnNumber()) continue;
            delayedDestroy.remove(d);
            CardInstance c = (CardInstance) d[0];
            if (c.incarnation() == (int) d[1] && c.zone().isOnField()) {
                noteDestroyer(c, (CardInstance) d[3]);
                events.add(new DuelEvent.CardDestroyed(c.uid, false));
                graveByEffect(c);
            }
        }
        // cartes qui restent « N tours adverses » : décompte à la fin de chaque tour adverse, puis Cimetière
        for (Map.Entry<Integer, Integer> en : List.copyOf(lingering.entrySet())) {
            CardInstance c = state.card(en.getKey());
            if (c == null || c.controller() == tp || en.getValue() >= SCRIPT_HELD) continue;
            int left = en.getValue() - 1;
            if (left > 0) lingering.put(en.getKey(), left);
            else {                                               // « you must destroy it » : détruite, pas seulement envoyée
                lingering.remove(en.getKey());
                events.add(new DuelEvent.CardDestroyed(c.uid, false));
                graveByEffect(c);
            }
        }
        if (state.player(tp).hand().size() > handLimit(tp) && !ruleActive(EffectParts.RestrictionKind.NO_HAND_LIMIT)) {
            discardPending = tp;
            return;
        }
        endTurnThenStart(DuelState.opponentOf(tp));
    }

    /** Fin du tour (effets différés « à la fin du tour », Final Countdown), puis tour suivant si le duel continue. */
    private void endTurnThenStart(int next) {
        runPhaseHooks("turn_end");
        if (!state.isOver()) startTurn(next);
    }

    /** La défausse de fin de tour attend que les déclencheurs de l'End Phase et leur chaîne soient résolus (sinon perdus). */
    private boolean discardNow() {
        return discardPending >= 0 && pendingTriggers.isEmpty() && heldTriggers.isEmpty() && state.chain().isEmpty() && responseWindow == null;
    }

    private String discard(int player, List<Integer> uids) {
        if (!discardNow()) return E_WRONG_PHASE;
        if (player != discardPending) return E_NOT_YOUR_TURN;
        int excess = state.player(player).hand().size() - handLimit(player);
        if (uids.size() != excess || new HashSet<>(uids).size() != excess) return E_DISCARD;
        for (int uid : uids) {
            CardInstance c = state.card(uid);
            if (c == null || c.zone() != ZoneType.HAND || c.controller() != player) return E_DISCARD;
        }
        for (int uid : uids) {
            CardInstance c = state.card(uid);
            events.add(new DuelEvent.CardDiscarded(uid, player));
            moveCard(c, ZoneType.GRAVEYARD, -1);
        }
        discardPending = -1;
        endTurnThenStart(DuelState.opponentOf(player));
        return null;
    }

    // ---------------------------------------------------------------- primitives

    private boolean draw(int player) {
        List<CardInstance> deck = state.player(player).deck();
        if (deck.isEmpty()) {
            state.endDuel(DuelState.opponentOf(player), "deck_out");
            return false;
        }
        CardInstance top = deck.getFirst();
        state.moveCard(top, ZoneType.HAND, player, -1);
        events.add(new DuelEvent.CardDrawn(player, top.uid));
        checkWinConditions();                                   // ex. Exodia : victoire dès la pioche
        for (Object[] w : List.copyOf(drawWatchers)) {         // Deck Devastation Virus : chaque carte piochée
            if ((int) w[0] != player) continue;
            if ((int) w[1] < state.turnNumber()) { drawWatchers.remove(w); continue; }
            @SuppressWarnings("unchecked") var f = (java.util.function.BiConsumer<EffectContext, CardInstance>) w[3];
            asEffectOf((int) w[4], () -> f.accept(new Ctx((CardInstance) w[2], (int) w[4], List.of()), top));
        }
        return true;
    }

    /** Monstre retourné face verso par un effet : uid → {incarnation, joueur de l'effet} (D.D. Trap Hole). */
    private final Map<Integer, int[]> hiders = new HashMap<>();

    /** {player, dernier tour, source, action, contrôleur} : voir {@link EffectContext#watchDraws}. */
    private final List<Object[]> drawWatchers = new ArrayList<>();

    private final List<Object[]> additionWatchers = new ArrayList<>();     // {joueur, tour, source, action, contrôleur}
    private final boolean[] additionSeen = new boolean[2];                 // ajout Deck/Cimetière → main pas encore traité

    private void flushAdditions() {
        for (int p = 0; p < 2; p++) {
            if (!additionSeen[p]) continue;
            additionSeen[p] = false;
            for (Object[] w : List.copyOf(additionWatchers)) {
                if ((int) w[1] != state.turnNumber()) { additionWatchers.remove(w); continue; }
                if ((int) w[0] == p) asEffectOf((int) w[4], () ->
                        ((EffectParts.Resolution) w[3]).resolve(new Ctx((CardInstance) w[2], (int) w[4], List.of())));
            }
        }
    }

    /** « If this face-up card would leave the field, banish it instead » (EDOPro : LEAVE_FIELD_REDIRECT, même effets annulés). */
    private boolean banishedIfItLeaves(CardInstance c, ZoneType to) {
        if (c.zone().isOnField() && !to.isOnField() && marked(banishOnLeave, c)) return true;
        if (c.zone().isOnField() && !to.isOnField() && (resolving != null ? resolving.controller() != c.controller()     // Mine Mole
                : effectActor >= 0 && effectActor != c.controller())
                && c.isFaceUp() && hasOwnRule(c, EffectParts.RestrictionKind.BANISHED_WHEN_REMOVED_BY_OPPONENT) && !effectsNegated(c)) return true;
        return c.zone().isOnField() && !to.isOnField() && c.isFaceUp() && (restricted(c, EffectParts.RestrictionKind.BANISHED_WHEN_IT_LEAVES)
                || effectsOf(c).stream().anyMatch(e -> e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.BANISHED_WHEN_IT_LEAVES));
    }

    private static boolean marked(Map<Integer, Integer> marks, CardInstance c) {
        Integer i = marks.get(c.uid);
        return i != null && i == c.incarnation();
    }

    public static final String SHUFFLE_ON_LEAVE = "shuffle_on_leave";

    private void moveCard(CardInstance c, ZoneType to, int sequence) { moveCard(c, to, sequence, c.controller()); }

    /** Envoi au Cimetière par un effet de carte hors résolution (remplacement de destruction, destruction différée ou d'entretien). */
    private void graveByEffect(CardInstance c) {
        ZoneType from = c.zone();
        moveCard(c, ZoneType.GRAVEYARD, -1);
        if (c.zone() == ZoneType.GRAVEYARD && from != ZoneType.GRAVEYARD) events.add(new DuelEvent.GraveByCardEffect(c.uid, from));
    }

    private CardInstance lastMoved;

    /** Renvoi à la main / au Deck par une carte, hors des actions des scripts (retours différés, remplacements) : Madolche Ticket. */
    /** Dizzying Winds of Yosen Village : « shuffle it into the Deck instead ». */
    private boolean shuffledInsteadOfHand(CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && !c.isToken()
                && restricted(c, EffectParts.RestrictionKind.SHUFFLED_INSTEAD_OF_HAND);
    }

    private void moveBackByEffect(CardInstance c, ZoneType to, int sequence) {
        ZoneType from = c.zone();
        if (to == ZoneType.HAND && shuffledInsteadOfHand(c)) {
            new Ctx(c, c.owner, List.of()).shuffleIntoDeckOf(c, c.owner);
            return;
        }
        lastMoved = c;
        moveCard(c, to, sequence, c.owner);
        CardInstance moved = lastMoved;                                        // nouvelle instance (et uid) au retour au Deck
        if (from != ZoneType.GRAVEYARD && !from.isOnField() || moved.zone() != ZoneType.HAND && moved.zone() != ZoneType.DECK) return;
        Ctx info = new Ctx(c, c.owner, List.of());                             // ce qu'elle était : lu sur l'ancienne instance
        events.add(new DuelEvent.ReturnedByEffect(moved.uid, from, from.isOnField() ? info.controllerWhenItLeftTheField(c) : c.owner,
                from == ZoneType.GRAVEYARD || info.wasFaceUpWhenItLeftTheField(c), resolving == null ? -1 : resolving.controller()));
    }

    private void moveCard(CardInstance c, ZoneType to, int sequence, int controller) {
        ZoneType from = c.zone();
        if (from == ZoneType.SPELL_TRAP_ZONE && to == ZoneType.MONSTER_ZONE) {   // Carte Équipement redevenue monstre (Vylon Polytope)
            int[] worn = equipBonus.remove(c.uid);
            if (worn != null) {
                CardInstance holder = state.card(worn[0]);
                if (holder != null && holder.zone() == ZoneType.MONSTER_ZONE) holder.addStatModifier(-worn[1], -worn[2]);
                unionState.remove(c.uid);
            }
            c.setEquippedTo(null);
        }
        // « mélangée dans le Deck quand elle quitte le Terrain » (Gladiator Beast Darius)
        int[] leave = cardCounters.get(c.uid + ":" + SHUFFLE_ON_LEAVE);
        boolean wall = !to.isOnField() && to != ZoneType.OVERLAY && !c.isToken() && noBanishing();
        if (wall && to == ZoneType.BANISHED) return;                                  // Imperial Iron Wall
        if (from == ZoneType.DECK && to == ZoneType.GRAVEYARD && cardRestrictionActive(EffectParts.RestrictionKind.NO_DECK_TO_GRAVEYARD))
            return;                                                                     // Dimension Fortress Weapon
        if (from.isOnField() && to == ZoneType.GRAVEYARD && marked(bottomOnLeave, c)) {
            bottomOnLeave.remove(c.uid);
            to = ZoneType.DECK;
            sequence = -1;
        }
        if (to == ZoneType.DECK && graveToDeckBanished(c)) to = ZoneType.BANISHED;
        if (from == ZoneType.GRAVEYARD && to == ZoneType.HAND && !wall && !noBanishing()
                && cardRestrictionActive(EffectParts.RestrictionKind.GRAVEYARD_TO_HAND_BANISHED)) to = ZoneType.BANISHED;
        int[] exile = cardCounters.get(c.uid + ":" + EffectContext.BANISH_ON_LEAVE);          // Assault Revival
        if (from.isOnField() && !to.isOnField() && to != ZoneType.OVERLAY && exile != null && exile[0] == c.incarnation() && exile[1] == 1
                && !wall) to = ZoneType.BANISHED;
        boolean shuffleOnLeave = from.isOnField() && !to.isOnField() && to != ZoneType.OVERLAY && leave != null && leave[0] == c.incarnation() && leave[1] == 1;
        if (shuffleOnLeave) to = ZoneType.DECK;
        if (to == ZoneType.HAND && from.isOnField() && c.data.isMonster() && !c.data.isExtraDeck() && !wall
                && restricted(c, EffectParts.RestrictionKind.BANISH_INSTEAD_OF_HAND)) to = ZoneType.BANISHED;
        if (to == ZoneType.HAND && from.isOnField() && !wall && resolving != null && banishedByReturner(c)) to = ZoneType.BANISHED;
        // un monstre Pendule qui quitte le terrain pour le Cimetière va face recto dans l'Extra Deck de son propriétaire —
        // sauf activation ou Invocation annulée (ocgcore : STATUS_ACTIVATE_DISABLED / SUMMON_DISABLED)
        if (from.isOnField() && !to.isOnField() && to != ZoneType.OVERLAY && marked(deckBottomOnLeave, c)) {
            to = ZoneType.DECK;
            sequence = -1;
            controller = c.owner;
        }
        boolean pendulumToExtra = to == ZoneType.GRAVEYARD && from.isOnField() && c.isPendulumCard()
                && !Integer.valueOf(c.incarnation()).equals(annulled.get(c.uid));
        if (pendulumToExtra) to = ZoneType.EXTRA_DECK;
        if (!wall && (to == ZoneType.GRAVEYARD && restricted(c, EffectParts.RestrictionKind.BANISH_INSTEAD) || to != ZoneType.OVERLAY && banishedIfItLeaves(c, to)))
            to = ZoneType.BANISHED;   // Banisher of the Light, Dark Magician of Chaos
        // une carte de l'Extra Deck (Fusion…) qui serait renvoyée dans la main ou le Deck retourne dans l'Extra Deck
        if ((to == ZoneType.HAND || to == ZoneType.DECK) && c.data.isExtraDeck()) to = ZoneType.EXTRA_DECK;
        if (to == ZoneType.GRAVEYARD && from.isOnField() && c.isFaceUp() && !c.isToken() && !c.data.isExtraDeck()
                && hasOwnRule(c, EffectParts.RestrictionKind.DECK_TOP_INSTEAD_OF_GRAVEYARD) && !effectsNegated(c)) {   // Archlord Kristya
            to = ZoneType.DECK;
            sequence = 0;
            controller = c.owner;
        }
        if (from == ZoneType.OVERLAY && to == ZoneType.GRAVEYARD && !banishForbidden(c.owner)
                && hasOwnRule(c, EffectParts.RestrictionKind.BANISHED_INSTEAD_AS_MATERIAL)) to = ZoneType.BANISHED;
        boolean asSpell = to == ZoneType.GRAVEYARD && from == ZoneType.MONSTER_ZONE && c.isFaceUp() && destroyedJustNow(c)
                && (hasOwnRule(c, EffectParts.RestrictionKind.PLACED_AS_SPELL_WHEN_DESTROYED)
                        || hasOwnRule(c, EffectParts.RestrictionKind.MAY_BE_PLACED_AS_SPELL_WHEN_DESTROYED) && !spellDeclined.remove(c.uid))
                && !effectsNegated(c)
                && state.player(c.owner).freeSpellTrapZone() >= 0;                             // Crystal Beasts
        if (asSpell) { to = ZoneType.SPELL_TRAP_ZONE; controller = c.owner; sequence = state.player(c.owner).freeSpellTrapZone(); }
        if (from.isOnField() && (!to.isOnField() || asSpell)) onLeaveField(c);
        boolean wasGemini = c.geminiUnlocked() && from.isOnField();
        if (from == ZoneType.OVERLAY)
            for (int p = 0; p < 2; p++)
                for (CardInstance xyz : state.player(p).monsters())
                    if (xyz.overlayUnits().contains(c)) events.add(new DuelEvent.MaterialDetached(xyz.uid));
        lastMoved = state.moveCard(c, to, controller, sequence);
        if (to == ZoneType.HAND && (from == ZoneType.DECK || from == ZoneType.GRAVEYARD)) additionSeen[lastMoved.controller()] = true;
        if (from == ZoneType.DECK && excavatedNow.remove(c.uid) && to == ZoneType.GRAVEYARD) excavatedSent.put(c.uid, c.incarnation());
        if (to == ZoneType.BANISHED && from != to) banishTurns.put(c.uid, new int[]{c.incarnation(), state.turnNumber()});
        if (wasGemini) cardCounters.put(c.uid + ":was_gemini", new int[]{c.incarnation(), 1});   // Gemini Trap Hole
        if (shuffleOnLeave && c.zone() == ZoneType.DECK) state.shuffleDeck(c.owner, rng);
        if (asSpell || pendulumToExtra && c.zone() == ZoneType.EXTRA_DECK) c.setFaceUp(true);   // même s'il était Posé face verso
        events.add(new DuelEvent.CardMoved(c.uid, from, to));
        if (to == ZoneType.BANISHED && from != to && resolving != null && resolving.source().data.isMonster()   // Mirror of the Ice Barrier
                && resolving.effect().type() != EffectType.CARD_ACTIVATION)
            monsterBanishers.put(c.uid, new int[]{c.incarnation(), resolving.controller()});
        if (to == ZoneType.BANISHED && from != to && resolving != null)
            banisherCards.put(c.uid, new long[]{c.incarnation(), resolving.source().data.id()});
        if (from == ZoneType.MONSTER_ZONE && to != from && resolving != null)                  // Fortune Lady Light ; shortcut: « par un effet » = pendant un maillon, élargir si une carte hors chaîne l'exige
            leftByEffect.put(c.uid, c.incarnation());
        if (from == ZoneType.MONSTER_ZONE && to != from && to != ZoneType.OVERLAY && resolving != null)
            removedBy.put(c.uid, new int[]{c.incarnation(), resolving.controller()});          // Evilswarm Coppelia
        if (c.zone() == ZoneType.GRAVEYARD && from.isOnField() && resolving != null)          // Malice Doll of Demise
            graveSenders.put(c.uid, new Object[]{c.incarnation(), resolving.source().data});
        if (c.zone() == ZoneType.GRAVEYARD && from == ZoneType.HAND && resolving != null)     // Pinecono (envoyé par « Acorno »)
            handSenders.put(c.uid, new Object[]{c.incarnation(), resolving.source().data});
        if (to == ZoneType.MONSTER_ZONE && from != to) arrivedFrom.put(c.uid, new Object[]{from, c.incarnation()});
        if (!zoneBlocks.isEmpty() || !conditionalBlocks.isEmpty()) refreshBlockedZones();
    }

    /** La 1re carte face recto dont la règle {@code NEGATES_RESOLVING_THEN_SENT} vise ce maillon part au Cimetière et l'annule. */
    private boolean negatedByScale(CardInstance src) {
        for (CardInstance scale : List.copyOf(state.allCards())) {
            if (!scale.zone().isOnField() || !scale.isFaceUp() || !mayDeclare(scale, EffectParts.RestrictionKind.NEGATES_RESOLVING_THEN_SENT)) continue;
            for (EffectDefinition e : effectsOf(scale)) {
                if (e.restriction() == null || e.restriction().kind() != EffectParts.RestrictionKind.NEGATES_RESOLVING_THEN_SENT
                        || effectsNegated(scale) || !e.restriction().affected().test(new Ctx(scale, scale.controller(), List.of()), src)) continue;
                new Ctx(scale, scale.controller(), List.of()).sendToGraveyard(scale);
                return true;
            }
        }
        return false;
    }

    /** Échelle Dinomist : « you can » annuler un effet qui cible une autre carte protégée, puis détruire l'Échelle. */
    private boolean negatedByTargetedScale(ChainLink link, Ctx rctx) {
        var kind = EffectParts.RestrictionKind.OPTIONAL_NEGATES_TARGETING_THEN_DESTROYED;
        if (link.targetUids().isEmpty() || !anyDeclares(kind)) return false;
        for (int p = 0; p < 2; p++)
            for (CardInstance scale : List.copyOf(state.player(p).pendulumScales())) {
                String used = "scale_negate:" + scale.uid + ":" + scale.incarnation();
                if (!mayDeclare(scale, kind) || effectsNegated(scale) || rctx.usedWhileFaceUp(used)) continue;
                Ctx own = new Ctx(scale, scale.controller(), List.of());
                boolean covered = false;
                for (int i = 0; i < link.targetUids().size() && !covered; i++) {
                    CardInstance t = state.card(link.targetUids().get(i));
                    boolean same = link.targetIncarnations().size() <= i || t != null && t.incarnation() == link.targetIncarnations().get(i);
                    if (t == null || t == scale || !same || !t.zone().isOnField() || !t.isFaceUp() || t.controller() != scale.controller()) continue;
                    covered = effectsOf(scale).stream().anyMatch(e -> e.restriction() != null && e.restriction().kind() == kind
                            && e.restriction().affected().test(own, t));
                }
                if (!covered || rctx.chooseOption(scale.controller(), "ygocraft.select.scale_negate",
                        List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) continue;
                new Ctx(scale, scale.controller(), List.of()).markUsedWhileFaceUp(used);
                annulScale(link);
                events.add(new DuelEvent.ActivationNegated(link.number(), link.source().uid, scale.controller(), -1));
                new Ctx(scale, scale.controller(), List.of()).destroy(scale);
                return true;
            }
        return false;
    }

    private static boolean isSynchro(CardInstance c) {
        return c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO;
    }

    private final Set<Integer> spellDeclined = new HashSet<>();        // « you can » refusé : va au Cimetière
    private final Map<Integer, Integer> spellAsked = new HashMap<>();   // uid → attaque pour laquelle la question a été posée
    private int pendingSpellVictim = -1;
    private Object[] pendingPendulumGuard;                                 // {clé « une fois par tour », joueur}
    private final Map<Integer, Integer> guardAsked = new HashMap<>();      // uid → attaque pour laquelle la question a été posée

    private boolean askPendulumGuard(CardInstance atk, CardInstance def) {
        int[] damage = null;
        for (CardInstance mine : def == null ? List.of(atk) : List.of(atk, def)) {
            int p = mine.controller();
            if (!mine.isPendulumCard()) continue;
            for (CardInstance scale : state.player(p).pendulumScales()) {
                String key = p + ":" + scale.data.id() + ":pend_guard";
                if (!hasOwnRule(scale, EffectParts.RestrictionKind.MAY_ZERO_PENDULUM_BATTLE_DAMAGE) || effectsNegated(scale)
                        || hardOptUsed.contains(key) || Integer.valueOf(attackSerial).equals(guardAsked.get(scale.uid))) continue;
                if (damage == null) damage = predictedBattleDamage();
                if (damage[p] <= 0) continue;
                guardAsked.put(scale.uid, attackSerial);
                pendingPendulumGuard = new Object[]{key, p};
                pendingSelect = new PendingDecision.SelectCards(p, "ygocraft.select.pendulum_guard",
                        List.of(scale.uid), List.of(scale.data.id()), 0, 1);
                return true;
            }
        }
        return false;
    }

    private boolean mayBePlacedAsSpell(CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && hasOwnRule(c, EffectParts.RestrictionKind.MAY_BE_PLACED_AS_SPELL_WHEN_DESTROYED)
                && !effectsNegated(c) && state.player(c.owner).freeSpellTrapZone() >= 0;
    }

    private boolean destroyedJustNow(CardInstance c) {
        return !events.isEmpty() && events.getLast() instanceof DuelEvent.CardDestroyed d && d.uid() == c.uid;
    }

    // ---------------------------------------------------------------- zones bloquées, Types, attaques passées

    private final Map<Integer, int[]> sentByEffect = new HashMap<>();  // uid → {incarnation, tour, joueur de l'effet}
    private final Map<Integer, int[]> sentFromFieldByEffect = new HashMap<>(); // envoi (sans destruction) : même format
    private final Map<Integer, Object[]> arrivedFrom = new HashMap<>(); // monstre du Terrain → {zone d'où il vient, incarnation}
    private final Map<Integer, Object[]> effectSummoners = new HashMap<>(); // uid → {incarnation, carte dont l'effet l'a Invoqué}
    private final Map<Integer, Integer> leftByEffect = new HashMap<>();   // sorti d'une Zone Monstre par un effet : uid → incarnation
    private final Map<Integer, int[]> removedBy = new HashMap<>();   // uid -> {incarnation, joueur de l'effet qui l'a retiré}
    private final Map<Integer, int[]> monsterBanishers = new HashMap<>(); // uid banni → {incarnation, contrôleur de l'effet de monstre}
    private final Map<Integer, long[]> banisherCards = new HashMap<>();  // uid banni → {incarnation, id de la carte de l'effet}
    private final Map<Integer, Object[]> costSenders = new HashMap<>();   // uid → {incarnation, carte dont le coût l'a envoyée au Cimetière}
    private final Map<Integer, Object[]> graveSenders = new HashMap<>(); // uid → {incarnation, carte dont l'effet l'a envoyée du Terrain au Cimetière}
    private final Map<Integer, Object[]> handSenders = new HashMap<>();   // idem, envoyée de la main
    private final List<Object[]> endOfTurnReturns = new ArrayList<>(); // {carte, incarnation}
    private final List<Object[]> standbySummons = new ArrayList<>();   // {carte, incarnation, joueur, position, tour}
    private final List<Object[]> zoneBlocks = new ArrayList<>();       // {carte, incarnation, masque de 20 bits : 10 Monstre puis 10 Magie/Piège}
    private final List<Object[]> conditionalBlocks = new ArrayList<>(); // {carte source, masque, condition} : Ghostrick Socuteboss
    private final List<Object[]> fieldReturns = new ArrayList<>();     // {carte, incarnation, joueur, zone, position, contrôleur, tour}
    private final Map<Integer, int[]> typeStamps = new HashMap<>();    // uid → {incarnation, ordre de déclaration}
    private final Map<Integer, int[]> faceUpClock = new HashMap<>(), attackEndClock = new HashMap<>(); // uid → {incarnation, instant}
    private int clock;

    private boolean blockActive(Object[] b) {
        CardInstance c = (CardInstance) b[0];
        return c.incarnation() == (int) b[1] && (!c.zone().isOnField() || (c.isFaceUp() && !effectsNegated(c)));
    }

    @SuppressWarnings("unchecked")
    private boolean holds(Object[] block) { return ((java.util.function.Predicate<DuelState>) block[2]).test(state); }

    private void refreshBlockedZones() {
        zoneBlocks.removeIf(b -> ((CardInstance) b[0]).incarnation() != (int) b[1]);
        int mask = 0;
        for (Object[] b : zoneBlocks) if (blockActive(b)) mask |= (int) b[2];
        conditionalBlocks.removeIf(b -> !holds(b));
        for (Object[] b : conditionalBlocks) mask |= (int) b[1];
        // bits 20-21 : zones Extra, vues du joueur 0 (séquences 5 et 6) ; la 5 d'un joueur est la 6 de l'autre
        int extra = mask >> 20 & 3, mirrored = (extra & 1) << 1 | extra >> 1;
        for (int p = 0; p < 2; p++)
            state.setBlockedZones(p, mask >> (5 * p) & 31 | (p == 0 ? extra : mirrored) << 5, mask >> (10 + 5 * p) & 31);
    }

    private final List<Object[]> endPhaseReturns = new ArrayList<>(); // {carte, incarnation, joueur adverse, restantes, position, contrôleur}

    /** U.A. Penalty Box : à la n-ième End Phase de l'adversaire, le monstre revient (zone libre, même position). */
    private void returnAtOpponentEndPhase(int turnPlayer) {
        for (Object[] r : List.copyOf(endPhaseReturns)) {
            if ((int) r[2] != turnPlayer) continue;
            r[3] = (int) r[3] - 1;
            if ((int) r[3] > 0) continue;
            endPhaseReturns.remove(r);
            CardInstance c = (CardInstance) r[0];
            if (c.incarnation() != (int) r[1] || c.zone() != ZoneType.BANISHED) continue;
            if (!c.data.isMonster()) { moveCard(c, ZoneType.GRAVEYARD, -1); continue; }   // Piège-Monstre (ocgcore : au Cimetière)
            int controller = (int) r[5], seq = state.player(controller).freeMonsterZone();
            if (seq < 0) { moveCard(c, ZoneType.GRAVEYARD, -1); continue; }
            moveCard(c, ZoneType.MONSTER_ZONE, seq, controller);
            BattlePosition pos = (BattlePosition) r[4];
            c.setPosition(!pos.isFaceUp() && faceDownForbidden() ? BattlePosition.FACE_UP_DEFENSE : pos);
            c.setTurnPlaced(state.turnNumber());
        }
    }

    /** Dimensionhole : le monstre revient dans sa zone, dans la même position. */
    private void returnMonstersAtStandby() {
        for (Object[] h : List.copyOf(phaseHooks)) {                     // « during the next Standby Phase » (D/D/D Wave King Caesar)
            if (!"standby".equals(h[1]) || (int) h[0] >= state.turnNumber()) continue;
            phaseHooks.remove(h);
            asEffectOf((int) h[3], () -> ((EffectParts.Resolution) h[4]).resolve(new Ctx((CardInstance) h[2], (int) h[3], List.of())));
        }
        for (Object[] r : List.copyOf(standbySummons)) {                 // Revival Jam
            if ((int) r[2] != state.turnPlayer() || (int) r[4] >= state.turnNumber()) continue;
            standbySummons.remove(r);
            CardInstance c = (CardInstance) r[0];
            if (c.incarnation() == (int) r[1] && (c.zone() == ZoneType.GRAVEYARD || c.zone() == ZoneType.BANISHED))
                new Ctx(c, (int) r[2], List.of()).specialSummon(c, (int) r[2], (BattlePosition) r[3]);
        }
        for (Object[] r : List.copyOf(fieldReturns)) {
            if ((int) r[2] >= 0 && (int) r[2] != state.turnPlayer() || (int) r[6] >= state.turnNumber()) continue;
            fieldReturns.remove(r);
            CardInstance c = (CardInstance) r[0];
            int seq = (int) r[3], controller = (int) r[5];
            if (seq < 0) seq = state.player(controller).freeMonsterZone();          // Future Visions : n'importe quelle zone libre
            if (c.incarnation() != (int) r[1]) continue;
            if (seq < 0 || state.player(controller).monsterZone(seq) != null) {      // plus de zone libre : au Cimetière (règle)
                if (c.zone() == ZoneType.BANISHED) moveCard(c, ZoneType.GRAVEYARD, -1);
                continue;
            }
            // un Piège-Monstre banni n'est plus un monstre : au retour, au Cimetière (ocgcore, move_to_field)
            if (!c.data.isMonster()) { if (c.zone() == ZoneType.BANISHED) moveCard(c, ZoneType.GRAVEYARD, -1); continue; }
            moveCard(c, ZoneType.MONSTER_ZONE, seq, controller);
            BattlePosition pos = (BattlePosition) r[4];
            c.setPosition(!pos.isFaceUp() && faceDownForbidden() ? BattlePosition.FACE_UP_DEFENSE : pos);
            c.setTurnPlaced(state.turnNumber());
        }
    }

    /** Type actuel d'un monstre, effets compris (DNA Surgery, Parasite Paracide). */
    public MonsterRace currentRace(CardInstance c) { return raceOf(c); }

    public com.ygocraft.engine.card.Attribute currentAttribute(CardInstance c) { return attributeOf(c); }

    /** Sacrifice : noté avec le Type du monstre à ce moment (Super Rejuvenation). */
    private final Map<Integer, Integer> tributedLife = new HashMap<>();   // uid → incarnation née du Sacrifice

    private void recordTribute(CardInstance c, int player) {
        if (c == null || !c.data.isMonster()) return;
        tributedAt.put(c.uid, state.turnNumber());
        if (c.zone() != ZoneType.GRAVEYARD) events.add(new DuelEvent.Tributed(c.uid));   // banni du Cimetière pour un Rituel : pas un Sacrifice
        tributedLife.put(c.uid, c.incarnation() + 1);          // la carte change de zone juste après
        MonsterRace race = c.zone() == ZoneType.MONSTER_ZONE ? raceOf(c) : c.data.monster().race();
        turnTributesAndDiscards.add(new int[]{state.turnNumber(), player, race.ordinal(), c.isToken() ? 2 : 1});
    }

    /** Effets différés de CE tour (After the Struggle, Super Rejuvenation) : appliqués une seule fois, sans chaîne. */
    private void runPhaseHooks(String when) {
        for (Object[] h : List.copyOf(phaseHooks)) {
            if (!when.equals(h[1]) || (int) h[0] > state.turnNumber()) continue;    // tour suivant : on garde
            phaseHooks.remove(h);
            if ((int) h[0] != state.turnNumber()) continue;
            asEffectOf((int) h[3], () -> ((EffectParts.Resolution) h[4]).resolve(new Ctx((CardInstance) h[2], (int) h[3], List.of())));
        }
    }

    private MonsterRace raceOf(CardInstance c) {
        if (mirrored(c) != null) return raceOf(mirrored(c));
        if (c.data.monster() == null) return null;
        MonsterRace printed = c.data.monster().race();
        if ((c.zone() == ZoneType.GRAVEYARD || c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()) && zombified()) return MonsterRace.ZOMBIE;
        if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return printed;
        MonsterRace out = hasOwnRule(c, EffectParts.RestrictionKind.BECOMES_EARTH_DINOSAUR) && !effectsNegated(c) ? MonsterRace.DINOSAUR : printed;
        int best = -1;
        int[] temp = tempRaces.get(c.uid);                         // D. Tribe : jusqu'à la End Phase
        if (temp != null && temp[0] == c.incarnation() && temp[3] >= state.turnNumber()) {
            out = MonsterRace.values()[temp[1]];
            best = temp[2];
        }
        if (c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && restricted(c, EffectParts.RestrictionKind.TREATED_AS_PLANT))
            return MonsterRace.PLANT;                             // Ivy Shackles
        if (restricted(c, EffectParts.RestrictionKind.TREATED_AS_REPTILE)) return MonsterRace.REPTILE;   // Reptilianne Rage
        if (restricted(c, EffectParts.RestrictionKind.TREATED_AS_DRAGON)) return MonsterRace.DRAGON;     // Buster Dragon
        if (!typeStamps.isEmpty()) for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp()) continue;
            int[] stamp = typeStamps.get(src.uid);
            if (stamp == null || stamp[0] != src.incarnation() || stamp[1] <= best || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src)) {
                Ctx sctx = new Ctx(src, src.controller(), List.of());
                if (e.restriction() == null || e.restriction().kind() != EffectParts.RestrictionKind.BECOMES_DECLARED_TYPE
                        || !e.restriction().affected().test(sctx, c)) continue;
                best = stamp[1];
                out = sctx.declaredType(src);
            }
        }
        return out;
    }

    private boolean isLightTarget(CardInstance m) {
        return m.isFaceUp() && attributeOf(m) == com.ygocraft.engine.card.Attribute.LIGHT;
    }

    private com.ygocraft.engine.card.Attribute attributeOf(CardInstance c) {
        if (mirrored(c) != null) return attributeOf(mirrored(c));
        if (!c.data.isMonster()) return null;   // Magie/Piège (au Cimetière, Sacrifiée…) : aucun Attribut
        com.ygocraft.engine.card.Attribute out = c.data.monster().attribute();
        if ((c.zone() == ZoneType.GRAVEYARD || c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp())
                && restricted(c, EffectParts.RestrictionKind.BECOMES_DARK)) return com.ygocraft.engine.card.Attribute.DARK;   // Advanced Dark
        if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return out;
        if (hasOwnRule(c, EffectParts.RestrictionKind.BECOMES_EARTH_DINOSAUR) && !effectsNegated(c)) out = com.ygocraft.engine.card.Attribute.EARTH;
        int best = -1;
        if (!attributeStamps.isEmpty()) for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp()) continue;
            int[] stamp = attributeStamps.get(src.uid);
            if (stamp == null || stamp[0] != src.incarnation() || stamp[1] <= best || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src)) {
                if (e.restriction() == null || e.restriction().kind() != EffectParts.RestrictionKind.BECOMES_DECLARED_ATTRIBUTE
                        || !e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), c)) continue;
                best = stamp[1];
                out = com.ygocraft.engine.card.Attribute.values()[stamp[2]];
            }
        }
        int[] own = attributeChanges.get(c.uid);
        if (own != null && own[0] == c.incarnation() && own[1] > best && own[3] >= state.turnNumber())
            out = com.ygocraft.engine.card.Attribute.values()[own[2]];
        return out;
    }

    private static final String NEW_ATTRIBUTE = "shown_new_attribute";
    private final Map<Integer, int[]> attributeChanges = new HashMap<>(); // uid → {incarnation, ordre, Attribut, dernier tour}
    private final Map<Integer, Map<com.ygocraft.engine.card.MonsterRace, Integer>> synchroRaceAttributes = new HashMap<>(); // Type → Attributs d'origine (bits)
    private final Map<Integer, Integer> synchroAttributes = new HashMap<>(); // uid du Synchro → Attributs des non-Syntoniseurs (bits)
    private final Map<Integer, List<int[]>> procedureBanished = new HashMap<>(); // uid → {uid banni, incarnation, position}

    private void noteDestroyer(CardInstance c, CardInstance source) {
        if (source == null) return;
        effectDestroyer.put(c.uid, source.uid);
        // une carte Monstre dans la zone Magie/Piège (Équipement, Échelle Pendule) a un effet de Magie
        destroyerKinds.put(c.uid, source.data.isTrap() && source.zone() != ZoneType.MONSTER_ZONE ? EffectContext.DESTROYER_TRAP
                : source.data.isSpell() || source.zone() == ZoneType.SPELL_TRAP_ZONE ? EffectContext.DESTROYER_SPELL
                : EffectContext.DESTROYER_MONSTER);
    }

    private final Map<Integer, int[]> synchroAttributeCounts = new HashMap<>(); // uid → nombre de Matériels par Attribut

    private void noteSynchroAttributes(CardInstance synchro, List<CardInstance> mats) {
        int[] counts = new int[com.ygocraft.engine.card.Attribute.values().length];
        for (CardInstance c : mats) counts[attributeOf(c).ordinal()]++;
        synchroAttributeCounts.put(synchro.uid, counts);
        int mask = 0;
        for (CardInstance c : mats)
            if (!c.data.monster().isTuner() && counter(c, EffectContext.TUNER_COUNTER) == 0) mask |= 1 << attributeOf(c).ordinal();
        synchroAttributes.put(synchro.uid, mask);
        var byRace = new java.util.EnumMap<com.ygocraft.engine.card.MonsterRace, Integer>(com.ygocraft.engine.card.MonsterRace.class);
        for (CardInstance c : mats)
            byRace.merge(raceOf(c), 1 << c.data.monster().attribute().ordinal(), (a, b) -> a | b);
        synchroRaceAttributes.put(synchro.uid, byRace);
    }

    private final Map<Integer, int[]> attributeStamps = new HashMap<>(); // uid → {incarnation, ordre, Attribut}
    private CardInstance punch;                                          // Destruction Punch actif pour le combat en cours
    private int punchController;

    /** Cartes qui ne restent sur le Terrain que sous une condition ; répété tant que quelque chose change. */
    private void removeUnsupportedCards() {
        if (anyDeclares(EffectParts.RestrictionKind.UNAFFECTED_BY_ALL_OTHER_CARDS_IF)
                || anyDeclares(EffectParts.RestrictionKind.UNAFFECTED_BY_OTHER_CARDS_EXCEPT))
            state.monstersOnField().forEach(this::immuneToAll);      // immunité acquise ou perdue au fil du jeu
        for (boolean changed = true; changed; ) {
            changed = false;
            for (CardInstance src : state.allCards()) {
                if (!src.zone().isOnField() || !src.isFaceUp() || effectsNegated(src)) continue;
                for (EffectDefinition e : effectsOf(src)) {
                    if (e.restriction() == null) continue;
                    boolean destroyed = e.restriction().kind() == EffectParts.RestrictionKind.DESTROYED_UNLESS;
                    if (!destroyed && e.restriction().kind() != EffectParts.RestrictionKind.SENT_TO_GRAVEYARD_UNLESS) continue;
                    if (e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), src)) continue;
                    if (destroyed && restricted(src, EffectParts.RestrictionKind.NOT_DESTROYED_BY_OWN_EFFECT)) continue;
                    if (destroyed) events.add(new DuelEvent.CardDestroyed(src.uid, false));
                    if (destroyed) selfDestroyed.put(src.uid, state.turnNumber());
                    graveByEffect(src);
                    if (destroyed) selfDestroyedAs.put(src.uid, src.incarnation());
                    changed = true;
                    break;
                }
            }
        }
    }

    private void recordAttackEnd() {
        if (pendingAttack == null) return;
        CardInstance atk = state.card(pendingAttack[0]);
        if (atk != null) attackEndClock.put(atk.uid, new int[]{atk.incarnation(), ++clock});
    }

    /** Prohibition : cette carte (hors du Terrain) ne peut pas être utilisée. */
    private final Map<Integer, Integer> silencedMonsters = new HashMap<>();   // uid → incarnation (forbidActivation)

    /** « Must be Special Summoned with a "Rank-Up-Magic" Spell Card targeting "X" » : X, sinon null (Number C88). */
    private static String rankUpOnlyFrom(com.ygocraft.engine.card.CardData d) {
        var m = d.text().contains("with a \"Rank-Up-Magic\"") ? RANK_UP_ONLY.matcher(d.text()) : null;
        return m != null && m.find() ? m.group(1) : null;
    }

    private static final java.util.regex.Pattern RANK_UP_ONLY = java.util.regex.Pattern.compile(
            "Must be Special Summoned with a \"Rank-Up-Magic\" Spell(?: Card)? targeting \"([^\"]+)\"");

    private boolean prohibited(CardInstance c) { return !c.zone().isOnField() && restricted(c, EffectParts.RestrictionKind.PROHIBITED); }

    private final List<Object[]> floatingRestrictions = new ArrayList<>();   // {dernier tour, type, filtre, source, contrôleur}
    /** Limite de main de chaque joueur (Hieroglyph Lithograph : 7 pour le reste du Duel). */
    private final int[] handLimit = {HAND_LIMIT, HAND_LIMIT};
    private final int[] lpPaidThisTurn = new int[2];                  // Life Absorbing Machine : LP payés pendant ce tour
    private final int[] lpPaidLastOwnTurn = new int[2];               // … et pendant le dernier tour de chaque joueur
    // shortcut: niveau gardé si la carte revient en main le même tour (EDOPro le perd) ; rare.
    private final Map<Integer, int[]> levelThisTurn = new HashMap<>();   // uid → {tour, Niveau} (Level Conversion Lab)
    private final int[] substituteTurn = {-1, -1};                     // Spirit Elimination : tour où il s'applique, par joueur
    private List<CardInstance> leavingMaterials = List.of();         // Matériels de la Fusion en cours de vérification
    private CardInstance consideredGone;                               // carte ignorée le temps d'une vérification (De-Fusion)
    private final int[] lastAttackTurn = {-1, -1};                     // dernier tour où chaque joueur a déclaré une attaque
    private final List<int[]> sourceBoosts = new ArrayList<>();        // {source, incarnation, monstre, incarnation, ATK, DEF}

    private int sourceBoost(CardInstance target, boolean atk) {
        int sum = 0;
        for (int[] b : sourceBoosts) {
            CardInstance src = state.card(b[0]);
            if (b[2] == target.uid && b[3] == target.incarnation() && src != null && src.incarnation() == b[1] && src.isFaceUp() && !shieldedFrom(target, src)) sum += b[atk ? 4 : 5];
        }
        return sum;
    }

    private final Set<Integer> battleAttackers = new HashSet<>();      // monstres qui ont attaqué pendant cette Battle Phase
    private final Map<Integer, Integer> attackedOnTurn = new HashMap<>();  // uid → dernier tour où il a déclaré une attaque
    private final Map<Integer, Integer> phaseBattlers = new HashMap<>();   // calcul des dommages de cette Battle Phase : uid → incarnation
    private final List<int[]> directDeclarations = new ArrayList<>();  // attaques directes de cette Battle Phase : {uid, incarnation}

    /** Compteur de carte : nombre de monstres Sacrifiés pour son Invocation (ou sa Pose) Normale. */
    static final String TRIBUTES_KEY = "~tributes", BANISHED_KEY = "~banished";
    /** Compteur posé sur un monstre Invoqué/Posé Normalement sans Sacrifice grâce à MAY_SUMMON_WITHOUT_TRIBUTES. */
    public static final String NO_TRIBUTE_KEY = "no_tribute";
    /** Compteur de carte : 1 si ce monstre a été Invoqué par Sacrifice (pas Posé), tant qu'il garde son incarnation. */
    static final String TRIBUTE_SUMMONED_KEY = "~tribute_summoned";
    /** Fushioh Richie : carte en cours d'Invocation par sa procédure (la seule façon de l'Invoquer Spécialement). */
    private CardInstance properSummonInProgress;

    private boolean faceDownForbidden() { return ruleActive(EffectParts.RestrictionKind.NO_FACE_DOWN_MONSTERS); }

    /** Une carte face recto non annulée impose cette règle à tout le duel (son filtre n'est pas utilisé). */
    /** Une carte face recto dont la règle NO_BATTLE_PHASE est vraie interdit la Battle Phase aux deux joueurs. */
    private boolean battlePhaseBarred() {
        for (Object[] f : floatingRestrictions)                  // Wattlemur : « during their next turn »
            if ((int) f[0] >= state.turnNumber() && f[1] == EffectParts.RestrictionKind.NO_BATTLE_PHASE && ((EffectParts.CardFilter) f[2])
                    .test(new Ctx((CardInstance) f[3], (int) f[4], List.of()), (CardInstance) f[3])) return true;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.NO_BATTLE_PHASE
                        && e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), src)) return true;
        }
        return false;
    }

    /** Une carte face recto (non annulée) de l'ADVERSAIRE de {@code player} porte cette règle globale (Protector of the Sanctuary). */
    /** Spirit Barrier / Hallowed Life Barrier : {@code player} ne subit pas ces dommages infligés par {@code src}. */
    private boolean damageToLp(int player, boolean effect) {
        if (effect && ruleActive(EffectParts.RestrictionKind.EFFECT_DAMAGE_TO_RECOVERY)) return true;
        if (effect && anyDeclares(EffectParts.RestrictionKind.EFFECT_DAMAGE_TO_RECOVERY_FOR_CONTROLLER))
            for (CardInstance s : state.allCards())
                if (s.zone() == ZoneType.MONSTER_ZONE && s.isFaceUp() && s.controller() == player
                        && hasOwnRule(s, EffectParts.RestrictionKind.EFFECT_DAMAGE_TO_RECOVERY_FOR_CONTROLLER) && !effectsNegated(s)) return true;
        for (Object[] f : floatingRestrictions)
            if (f[1] == EffectParts.RestrictionKind.DAMAGE_BECOMES_LP && (int) f[4] == player && (int) f[0] >= state.turnNumber()) return true;
        return false;
    }

    /** Vrais Compteurs (les autres clés « shown_ » sont des affichages). */
    private static final Set<String> COUNTER_KEYS = Set.of(EffectContext.KAIJU_COUNTER, "shown_counter", "shown_spell", "shown_bushido",
            "shown_shine", EffectContext.A_COUNTER, EffectContext.FOG_COUNTER, EffectContext.ICE_COUNTER, "shown_greed",
            "shown_venom", "shown_hyper_venom", "shown_wedge", "shown_genex",
            "shown_chronicle", "shown_guard", "shown_karakuri", "shown_destiny",
            "shown_string", "shown_pumpking", "shown_pumpkin", "shown_spellstone", "shown_balloon", "shown_performage");

    /** Gate Blocker : le joueur {@code placer} (son adversaire) ne place pas de Compteur sur une carte du Terrain. */
    private boolean counterBlocked(CardInstance c, String key, int placer) {
        if (!c.zone().isOnField() || !COUNTER_KEYS.contains(key) || !anyDeclares(EffectParts.RestrictionKind.OPPONENT_CANNOT_PLACE_COUNTERS)) return false;
        for (CardInstance s : state.allCards())
            if (s.zone() == ZoneType.MONSTER_ZONE && s.isFaceUp() && s.controller() != placer
                    && hasOwnRule(s, EffectParts.RestrictionKind.OPPONENT_CANNOT_PLACE_COUNTERS) && !effectsNegated(s)) return true;
        return false;
    }

    private boolean graveToDeckBanished(CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && !c.data.isExtraDeck() && ruleActive(EffectParts.RestrictionKind.GRAVEYARD_TO_DECK_BANISHED) && !noBanishing();
    }

    /** « You never take damage if the amount is less than or equal to this card's ATK » (Performage Trapeze Magician). */
    private boolean shruggedOff(int player, int amount) {
        var kind = EffectParts.RestrictionKind.CONTROLLER_TAKES_NO_DAMAGE_UP_TO_ATK;
        return amount > 0 && state.player(player).monsters().stream().anyMatch(m -> m.isFaceUp() && mayDeclare(m, kind)
                && !effectsNegated(m) && hasOwnRule(m, kind) && amount <= effectiveAtk(m));
    }

    private boolean damageBlocked(int player, CardInstance src, boolean battle) {
        if (ruleOfOpponentOf(player, EffectParts.RestrictionKind.OPPONENT_TAKES_NO_DAMAGE)) return true;
        if (state.player(player).lifePoints() < state.player(DuelState.opponentOf(player)).lifePoints()
                && ruleActive(EffectParts.RestrictionKind.LOWEST_LP_TAKES_NO_DAMAGE)) return true;
        for (Object[] f : floatingRestrictions)                       // « your opponent takes no damage this turn » (A Wild Monster Appears!)
            if ((int) f[0] >= state.turnNumber() && f[1] == EffectParts.RestrictionKind.OPPONENT_TAKES_NO_DAMAGE
                    && (int) f[4] == DuelState.opponentOf(player)) return true;
        if (src == null) return false;
        for (Object[] f : floatingRestrictions)
            if ((int) f[0] >= state.turnNumber() && (int) f[4] == player && blocksDamage((EffectParts.RestrictionKind) f[1], battle)
                    && ((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], player, List.of()), src)) return true;
        for (CardInstance s : state.allCards()) {
            if (!s.zone().isOnField() || !s.isFaceUp() || s.controller() != player || effectsNegated(s)) continue;
            for (EffectDefinition e : effectsOf(s))
                if (e.restriction() != null && blocksDamage(e.restriction().kind(), battle)
                        && e.restriction().affected().test(new Ctx(s, player, List.of()), src)) return true;
        }
        if (!battle) for (CardInstance s : state.player(player).graveyard()) {
            if (!mayDeclare(s, EffectParts.RestrictionKind.NO_EFFECT_DAMAGE_FROM_WHILE_IN_GRAVEYARD)) continue;
            for (EffectDefinition e : effectsOf(s))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.NO_EFFECT_DAMAGE_FROM_WHILE_IN_GRAVEYARD
                        && e.restriction().affected().test(new Ctx(s, player, List.of()), src)) return true;
        }
        return false;
    }

    private static boolean blocksDamage(EffectParts.RestrictionKind k, boolean battle) {
        return k == EffectParts.RestrictionKind.CONTROLLER_TAKES_NO_DAMAGE_FROM || battle && k == EffectParts.RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE
                || !battle && k == EffectParts.RestrictionKind.CONTROLLER_TAKES_NO_EFFECT_DAMAGE;
    }

    /** Limite de main effective (Enervating Mist : 5 pour l'adversaire de son contrôleur). */
    private int handLimit(int p) {
        int limit = ruleOfOpponentOf(p, EffectParts.RestrictionKind.OPPONENT_HAND_LIMIT_FIVE) ? Math.min(5, handLimit[p]) : handLimit[p];
        return controllerRule(p, EffectParts.RestrictionKind.CONTROLLER_HAND_LIMIT_THREE) ? Math.min(3, limit) : limit;   // Silent Wobby
    }

    private boolean ruleOfOpponentOf(int player, EffectParts.RestrictionKind kind) {
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || src.controller() == player || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == kind) return true;
        }
        return false;
    }

    /** Zombie World. La règle est cherchée avant « effets annulés ? », qui peut lui-même lire des Types. */
    private boolean zombified() {
        if (!anyDeclares(EffectParts.RestrictionKind.MONSTERS_BECOME_ZOMBIE)) return false;
        for (CardInstance src : state.allCards())
            if (src != consideredGone && src.zone().isOnField() && src.isFaceUp()
                    && hasOwnRule(src, EffectParts.RestrictionKind.MONSTERS_BECOME_ZOMBIE) && !effectsNegated(src)) return true;
        return false;
    }

    /** Imperial Iron Wall. */
    private boolean noBanishing() {
        return ruleActive(EffectParts.RestrictionKind.NO_BANISHING) || floatingRestrictions.stream()      // Artifact Lancea
                .anyMatch(f -> f[1] == EffectParts.RestrictionKind.NO_BANISHING && (int) f[0] >= state.turnNumber());
    }

    /** {@link #noBanishing}, ou Chaos Hunter chez l'adversaire de {@code player}. */
    private boolean banishForbidden(int player) {
        if (noBanishing()) return true;
        var kind = EffectParts.RestrictionKind.OPPONENT_CANNOT_BANISH;
        if (!anyDeclares(kind)) return false;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || src.controller() == player || !mayDeclare(src, kind) || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src)) if (e.restriction() != null && e.restriction().kind() == kind) return true;
        }
        return false;
    }

    /** Nombre de cartes face recto du Terrain qui portent cette règle (sans filtre). */
    private int activeRules(EffectParts.RestrictionKind kind) {
        if (!anyDeclares(kind)) return 0;
        int n = 0;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || !mayDeclare(src, kind) || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == kind) n++;
        }
        return n;
    }

    private boolean ruleActive(EffectParts.RestrictionKind kind) {
        if ((kind == EffectParts.RestrictionKind.NO_SEARCH || kind == EffectParts.RestrictionKind.EFFECT_DAMAGE_TO_RECOVERY)   // temporaires (Mistaken Arrest, D/D/D Rebel King Leonidas)
                && floatingRestrictions.stream().anyMatch(f -> f[1] == kind && (int) f[0] >= state.turnNumber())) return true;
        if (!anyDeclares(kind)) return false;
        for (CardInstance src : state.allCards()) {
            if (src == consideredGone || !src.zone().isOnField() || !src.isFaceUp() || !mayDeclare(src, kind) || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == kind) return true;
        }
        return false;
    }

    private final Map<Integer, Integer> deckByMonster = new HashMap<>();   // Felis : envoyée du Deck par un effet de monstre (uid → incarnation)
    private final Map<Integer, Object[]> controlLinks = new HashMap<>(); // carte source → {monstre, incarnation, ancien contrôleur}
    private final Map<Integer, Integer> fusionMaterials = new HashMap<>(); // Matériel (uid) → incarnation au Cimetière
    private final Map<Integer, Integer> pendulumFusions = new HashMap<>();   // Fusion (uid) → incarnation : faite avec un monstre Invoqué par Pendule
    private final Map<Integer, Object[]> fusions = new HashMap<>();      // Fusion (uid) → {incarnation, uids des Matériels}

    /** Ce qu'on sait d'une carte au moment où elle a quitté le Terrain, reporté sur sa nouvelle instance (Deck). */
    private void carryLeaveInfo(CardInstance c, CardInstance moved) {
        if (leftFieldFaceUp.containsKey(c)) leftFieldFaceUp.put(moved, leftFieldFaceUp.get(c));
        if (leftFieldZone.containsKey(c)) leftFieldZone.put(moved, leftFieldZone.get(c));
        if (leftFieldScale.contains(c)) leftFieldScale.add(moved);
        if (leftFieldPosition.containsKey(c)) leftFieldPosition.put(moved, leftFieldPosition.get(c));
        if (leftFieldLevel.containsKey(c)) leftFieldLevel.put(moved, leftFieldLevel.get(c));
        if (leftFieldMaterials.containsKey(c)) leftFieldMaterials.put(moved, leftFieldMaterials.get(c));
        if (leftFieldEquipped.containsKey(c)) leftFieldEquipped.put(moved, leftFieldEquipped.get(c));
        if (leftFieldLostTarget.contains(c)) leftFieldLostTarget.add(moved);
        if (leftFieldEquips.containsKey(c)) leftFieldEquips.put(moved, leftFieldEquips.get(c));
        if (leftFieldHolder.containsKey(c)) leftFieldHolder.put(moved, leftFieldHolder.get(c));
        if (leftFieldEquippedMonsters.contains(c)) leftFieldEquippedMonsters.add(moved);
        if (leftFieldEquipSpells.containsKey(c)) leftFieldEquipSpells.put(moved, leftFieldEquipSpells.get(c));
        if (leftFieldController.containsKey(c)) leftFieldController.put(moved, leftFieldController.get(c));
        if (leftFieldRace.containsKey(c)) leftFieldRace.put(moved, leftFieldRace.get(c));
        if (leftFieldWater.containsKey(c)) leftFieldWater.put(moved, leftFieldWater.get(c));
        if (leftFieldAtk.containsKey(c)) leftFieldAtk.put(moved, leftFieldAtk.get(c));
        if (leftFieldTuner.contains(c)) leftFieldTuner.add(moved);
        if (leftFieldNegated.contains(c)) leftFieldNegated.add(moved);
    }

    private void onLeaveField(CardInstance c) {
        softOptUsed.removeIf(k -> k.startsWith(c.uid + ":"));        // « once per turn » : une nouvelle carte en revenant
        leftFieldFaceUp.put(c, c.isFaceUp());
        leftFieldZone.put(c, c.zone());
        if (inPendulumZone(c)) leftFieldScale.add(c); else leftFieldScale.remove(c);
        if (c.zone() == ZoneType.MONSTER_ZONE) {
            leftFieldPosition.put(c, c.position());
            leftFieldLevel.put(c, effectiveLevel(c));
        }
        leftFieldMaterials.put(c, c.overlayUnits().size());
        if (c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.data.isMonster()           // Seigneurs Élémentaires : sans chaîne
                && hasOwnRule(c, EffectParts.RestrictionKind.SKIPS_NEXT_BATTLE_PHASE_WHEN_IT_LEAVES))
            new Ctx(c, c.controller(), List.of()).beforeNextDraw(c.controller(), later -> later.noBattlePhaseThisTurn());
        leftFieldController.put(c, c.controller());
        if (c.isFaceUp() && effectsNegated(c)) leftFieldNegated.add(c); else leftFieldNegated.remove(c);   // Magies et Pièges aussi (Oasis)
        if (c.data.isMonster()) {
            leftFieldWater.put(c, new Ctx(c, c.controller(), List.of()).hasAttribute(c, com.ygocraft.engine.card.Attribute.WATER));
            leftFieldRace.put(c, raceOf(c));
            leftFieldWind.put(c, new Ctx(c, c.controller(), List.of()).hasAttribute(c, com.ygocraft.engine.card.Attribute.WIND));
            if (new Ctx(c, c.controller(), List.of()).isTuner(c)) leftFieldTuner.add(c); else leftFieldTuner.remove(c);
            leftFieldAtk.put(c, c.isFaceUp() ? effectiveAtk(c) : 0);
            leftFieldEquips.put(c, (int) java.util.stream.IntStream.range(0, 2).mapToObj(state::player).flatMap(p -> p.spellTraps().stream())
                    .filter(e -> Integer.valueOf(c.uid).equals(e.equippedToUid())).count());
            leftFieldEquipSpells.put(c, java.util.stream.IntStream.range(0, 2).mapToObj(state::player).flatMap(p -> p.spellTraps().stream())
                    .filter(e -> Integer.valueOf(c.uid).equals(e.equippedToUid()) && e.isFaceUp() && e.data.isSpell()).map(e -> e.data).toList());
            if (java.util.stream.IntStream.range(0, 2).mapToObj(state::player).flatMap(p -> p.spellTraps().stream())
                    .anyMatch(e -> Integer.valueOf(c.uid).equals(e.equippedToUid()) && e.isFaceUp() && e.data.isMonster())) leftFieldEquippedMonsters.add(c);
            else leftFieldEquippedMonsters.remove(c);
        }
        if (equipBonus.containsKey(c.uid)) leftFieldHolder.put(c, equipBonus.get(c.uid)[0]);
        else leftFieldHolder.remove(c);
        if (equipBonus.containsKey(c.uid)) leftFieldEquipped.put(c, c.controller());
        else leftFieldEquipped.remove(c);
        if (lostTargetRule) leftFieldLostTarget.add(c);
        else leftFieldLostTarget.remove(c);
        releaseControl(c.uid);                                           // Dark Necrofear : le contrôle revient
        lingering.remove(c.uid);
        // un monstre Xyz qui quitte le terrain : ses unités de matériel vont au Cimetière
        for (CardInstance u : c.overlayUnits()) moveCard(u, ZoneType.GRAVEYARD, -1);
        int[] eq = equipBonus.remove(c.uid);
        if (eq != null) {
            CardInstance m = state.card(eq[0]);
            if (m != null && m.zone() == ZoneType.MONSTER_ZONE) m.addStatModifier(-eq[1], -eq[2]);
        }
    }

    /** Fin d'un contrôle lié à la carte source {@code sourceUid} : le monstre revient à son ancien contrôleur. */
    private void releaseControl(int sourceUid) {
        Object[] link = controlLinks.remove(sourceUid);
        if (link == null) return;
        CardInstance m = (CardInstance) link[0];
        controlEnded(m);
        int was = m.controller();
        if (m.zone() == ZoneType.MONSTER_ZONE && m.incarnation() == (int) link[1] && was != (int) link[2] && state.switchControl(m, (int) link[2]))
            events.add(new DuelEvent.ControlChanged(m.uid, was, (int) link[2]));
    }

    private void changeLp(int player, int delta) {
        int old = state.player(player).lifePoints();
        state.setLifePoints(player, old + delta);
        events.add(new DuelEvent.LifePointsChanged(player, old, state.player(player).lifePoints()));
    }

    /** Vérifications d'état permanentes (LP à 0, Équipements orphelins…). */
    /** Une restriction continue (carte source face recto sur le Terrain) s'applique-t-elle à ce monstre ? */
    /** Chain Energy : LP à payer par carte jouée depuis la main (somme des cartes face recto qui l'imposent). */
    private int handTax(CardInstance c, boolean summon) {
        // Queen of Thorns : 1000 LP par carte face recto pour Invoquer ce monstre depuis la main
        int tax = summon && c.data.isMonster() ? 1000 * restrictions(c, EffectParts.RestrictionKind.HAND_SUMMON_COSTS_1000) : 0;
        for (CardInstance src : state.allCards())
            if (src.zone().isOnField() && src.isFaceUp())
                if (!effectsNegated(src)) for (EffectDefinition e : effectsOf(src)) tax += e.handTax();
        return tax;
    }

    /** Tyrant's Tantrum : Magies à envoyer du Deck pour activer cette carte Magie. */
    private int deckSpellTax(int player, CardInstance c, EffectDefinition e) {
        return e.type() == EffectType.CARD_ACTIVATION && spellCard(c, e)
                ? opposingRules(player, EffectParts.RestrictionKind.OPPONENT_SPELLS_SEND_DECK_SPELL) : 0;
    }

    private int opposingRules(int player, EffectParts.RestrictionKind kind) {
        int n = 0;
        for (CardInstance src : state.allCards())
            if (src.zone().isOnField() && src.isFaceUp() && src.controller() != player && hasOwnRule(src, kind) && !effectsNegated(src)) n++;
        return n;
    }

    private List<CardInstance> deckSpells(int player) { return state.player(player).deck().stream().filter(x -> x.data.isSpell()).toList(); }

    /** Odd-Eyes Gravity Dragon : 500 LP par activation (carte ou effet) de l'adversaire. */
    private int effectTax(int player) {
        return anyDeclares(EffectParts.RestrictionKind.OPPONENT_ACTIVATIONS_COST_500)
                ? 500 * opposingRules(player, EffectParts.RestrictionKind.OPPONENT_ACTIVATIONS_COST_500) : 0;
    }

    private int spellTax(CardInstance c) {
        return c.data.isSpell() ? 500 * restrictions(c, EffectParts.RestrictionKind.SPELL_ACTIVATION_COSTS_500) : 0;
    }

    private boolean canPayHandTax(int player, CardInstance c, boolean summon) { int t = handTax(c, summon); return t == 0 || state.player(player).lifePoints() >= t; }

    /** Paie la taxe si possible. @return false (rien payé) si le joueur ne peut pas la payer */
    private boolean payHandTax(int player, CardInstance c, boolean summon) {
        int t = handTax(c, summon);
        if (t == 0) return true;
        if (state.player(player).lifePoints() < t) return false;
        lpPaidThisTurn[player] += t;
        changeLp(player, -t);
        return true;
    }

    /** Fin de la Battle Phase : seconde Battle Phase si elle a été accordée (Weather Report), sinon Main Phase 2. */
    private void leaveBattlePhase() {
        if (secondBattleTurn == state.turnNumber() && secondBattlePlayer == state.turnPlayer()) {
            secondBattleTurn = -1;
            battleAttackers.clear();
            directDeclarations.clear();
            phaseBattlers.clear();
            revertTempMods(EffectContext.Until.END_OF_BATTLE_PHASE);
            for (CardInstance m : state.player(state.turnPlayer()).monsters()) m.resetAttacks();
            setPhase(Phase.BATTLE, BattleStep.BATTLE);
            return;
        }
        if (ruleActive(EffectParts.RestrictionKind.NO_MAIN_PHASE_2)) endTurn();   // Terminal World
        else setPhase(Phase.MAIN2, null);
    }

    private int secondBattleTurn = -1, secondBattlePlayer = -1;
    /** Thunder of Ruler : tour sans Battle Phase (une Battle Phase « sautée » par Great Long Nose reste à sauter). */
    private int noBattlePhaseTurn = -1;
    private int battlePhaseTurn = -1;

    private final Map<Integer, int[]> effectShieldUsed = new HashMap<>();    // Abyssal Kingshark : {incarnation, tour}

    /** Non détruit au combat : toujours, ou une fois par tour (Gyroid : le bouclier n'est usé que s'il sert). */
    private final Set<Integer> battleSurvivors = new HashSet<>();       // « cannot be destroyed by this battle » (Hedge Guard)

    private boolean survivesBattle(CardInstance c) {
        if (battleShield != null && pendingAttack != null && battleShield[0] == c.uid && battleShield[1] == c.incarnation()
                && battleShield[2] == attackSerial) return true;
        if (battleSurvivors.contains(c.uid)) return true;
        if (protectedBattle == attackSerial) return true;
        if (restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE)) return true;
        if (sharedBattleShield(c)) return true;
        if (state.turnPlayer() != c.controller() && firstVictimSaved[c.controller()] != state.turnNumber()
                && restricted(c, EffectParts.RestrictionKind.FIRST_BATTLE_VICTIM_SAVED_PER_OPPONENT_TURN)) {
            firstVictimSaved[c.controller()] = state.turnNumber();
            return true;
        }
        int[] guard = synchroGuards.get(c.uid);                                          // Trust Guardian
        if (guard != null && guard[0] == c.incarnation() && guard[1] != state.turnNumber()) {
            guard[1] = state.turnNumber();
            guardPenalties.add(new Object[]{c, guard[2]});
            return true;
        }
        if (restricted(c, EffectParts.RestrictionKind.TWICE_PER_TURN_BATTLE_INDESTRUCTIBLE)) {          // Shield Wing
            int[] t = twiceShieldUsed.get(c.uid);
            if (t == null || t[0] != c.incarnation() || t[1] != state.turnNumber()) t = new int[]{c.incarnation(), state.turnNumber(), 0};
            if (t[2] < 2) { t[2]++; twiceShieldUsed.put(c.uid, t); return true; }
        }
        if (spendsOncePerTurnShield(c) || spendsTwiceShield(c)) return true;
        if (!restricted(c, EffectParts.RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE)) return equipShield(c, false);
        int[] u = battleShieldUsed.get(c.uid);
        if (u != null && u[0] == c.incarnation() && u[1] == state.turnNumber()) return false;
        battleShieldUsed.put(c.uid, new int[]{c.incarnation(), state.turnNumber()});
        return true;
    }

    /** Clock Resonator : le même bouclier sert au combat ou contre un effet, une fois par tour. */
    private boolean spendsOncePerTurnShield(CardInstance c) {
        int[] extra = turnShields.get(c.uid);                              // Stardust Spark Dragon
        if (extra != null && extra[0] == c.incarnation() && extra[1] == state.turnNumber() && extra[2] > 0) {
            extra[2]--;
            return true;
        }
        if (!restricted(c, EffectParts.RestrictionKind.ONCE_PER_TURN_INDESTRUCTIBLE)) return false;
        int[] u = effectShieldUsed.get(c.uid);
        if (u != null && u[0] == c.incarnation() && u[1] == state.turnNumber()) return false;
        effectShieldUsed.put(c.uid, new int[]{c.incarnation(), state.turnNumber()});
        return true;
    }

    /** Gagagashield : deux protections par tour, combat et effets confondus. */
    private boolean spendsTwiceShield(CardInstance c) {
        if (!restricted(c, EffectParts.RestrictionKind.TWICE_PER_TURN_INDESTRUCTIBLE)) return false;
        String key = c.uid + ":~twice";
        int[] t = cardCounters.get(key);
        int used = t == null || t[0] != c.incarnation() || t[1] / 4 != state.turnNumber() ? 0 : t[1] % 4;
        if (used >= 2) return false;
        cardCounters.put(key, new int[]{c.incarnation(), state.turnNumber() * 4 + used + 1});
        return true;
    }

    /** Spiritual Forest : un seul monstre par tour et par carte source. */
    private boolean sharedBattleShield(CardInstance c) {
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src)) {
                if (e.restriction() == null || e.restriction().kind() != EffectParts.RestrictionKind.ONE_BATTLE_SHIELD_PER_TURN
                        || !e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), c)) continue;
                int[] u = battleShieldUsed.get(src.uid);
                if (u != null && u[0] == src.incarnation() && u[1] == state.turnNumber()) continue;
                battleShieldUsed.put(src.uid, new int[]{src.incarnation(), state.turnNumber()});
                return true;
            }
        }
        return false;
    }

    /** Molting Escape, Silver Wing : un Équipement qui protège encore ce tour ; {@code shield_applied} le signale à la carte. */
    private boolean equipShield(CardInstance m, boolean byEffect) {
        boolean beads = false;
        for (Map.Entry<Integer, int[]> en : equipBonus.entrySet()) {
            CardInstance eq = en.getValue()[0] == m.uid ? state.card(en.getKey()) : null;
            if (eq == null || !eq.zone().isOnField() || !eq.isFaceUp() || effectsNegated(eq)) continue;
            if (byEffect && hasOwnRule(eq, EffectParts.RestrictionKind.EQUIP_SAVES_ONCE_FROM_EFFECTS)) {
                // « the first time » : tous les exemplaires servent à la même destruction (ocgcore, INDESTRUCTABLE_COUNT)
                Ctx worn = new Ctx(eq, eq.controller(), List.of());
                beads |= worn.cardCounter(eq, "shield_turn") != state.turnNumber();
                worn.setCardCounter(eq, "shield_turn", state.turnNumber());
                continue;
            }
            if (beads) continue;
            int max = hasOwnRule(eq, EffectParts.RestrictionKind.EQUIP_SAVES_ONCE_ALSO_EFFECTS) ? 1 : byEffect ? 0
                    : hasOwnRule(eq, EffectParts.RestrictionKind.EQUIP_SAVES_ONCE) ? 1
                    : hasOwnRule(eq, EffectParts.RestrictionKind.EQUIP_SAVES_TWICE) ? 2 : 0;
            if (max == 0) continue;
            Ctx ctx = new Ctx(eq, eq.controller(), List.of());
            int turn = state.turnNumber();
            int used = ctx.cardCounter(eq, "shield_turn") == turn ? ctx.cardCounter(eq, "shield_used") : 0;
            if (used >= max) continue;
            ctx.setCardCounter(eq, "shield_turn", turn);
            ctx.setCardCounter(eq, "shield_used", used + 1);
            ctx.setCardCounter(eq, "shield_applied", 1);
            return true;
        }
        return beads;
    }

    private boolean reflecting(int player) { return pendingAttack != null && reflectAttack == attackSerial && reflectPlayer == player; }

    /** Makyura the Destructor : tour où ce joueur peut encore activer 1 Piège de sa main (0 = aucun). */
    private final int[] trapFromHandTurn = new int[2];

    private boolean trapsFromHand(int player) { return trapFromHandTurn[player] == state.turnNumber() || trapsFromAttackedMonster(player); }

    /** Jetroid : son contrôleur peut activer des Pièges de sa main dans la chaîne qui répond à l'attaque adverse qui le vise. */
    private boolean trapsFromAttackedMonster(int player) {
        if (pendingAttack == null || answeredAttack == attackSerial || state.battleStep() != BattleStep.BATTLE || pendingAttack[1] == Action.DeclareAttack.DIRECT) return false;
        CardInstance a = state.card(pendingAttack[0]), t = state.card(pendingAttack[1]);
        return a != null && a.controller() != player && t != null && t.zone() == ZoneType.MONSTER_ZONE && t.controller() == player
                && t.isFaceUp() && restricted(t, EffectParts.RestrictionKind.TRAPS_FROM_HAND_WHEN_ATTACKED);
    }

    private boolean positionLocked(CardInstance c) {
        int[] l = positionLocks.get(c.uid);
        return l != null && l[0] == c.incarnation() && state.turnNumber() <= l[1];
    }

    /** Taxes d'attaque (carte source, taxe) des cartes face recto du Terrain qui concernent cet attaquant. */
    private List<Object[]> attackTaxes(CardInstance attacker) {
        List<Object[]> out = new ArrayList<>();
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp()) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.attackTax() != null && !effectsNegated(src) && e.attackTax().affected().test(new Ctx(src, src.controller(), List.of()), attacker))
                    out.add(new Object[]{src, e.attackTax()});
        }
        return out;
    }

    private boolean restricted(CardInstance target, EffectParts.RestrictionKind kind) { return restrictions(target, kind) > 0; }

    /** Restrictions qui protègent un JOUEUR (leur filtre désigne la carte qui inflige) : un monstre insensible aux Pièges n'y échappe pas. */
    private static final Set<EffectParts.RestrictionKind> PLAYER_PROTECTIONS = java.util.EnumSet.of(
            EffectParts.RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, EffectParts.RestrictionKind.CONTROLLER_TAKES_NO_DAMAGE_FROM,
            EffectParts.RestrictionKind.CONTROLLER_TAKES_NO_EFFECT_DAMAGE, EffectParts.RestrictionKind.NO_BATTLE_DAMAGE_FROM,
            EffectParts.RestrictionKind.HANDS_REVEALED);

    /** Nombre de cartes face recto (non annulées) dont cette restriction concerne {@code target}. */
    private final Map<Integer, Object[]> phaseShields = new HashMap<>();      // uid → {incarnation, tour, phase, source} (Tenken)

    /** Le monstre {@code target} est-il insensible à la carte {@code by} ({@code null} = ses effets sont annulés) ? */
    private boolean phaseShielded(CardInstance target, CardInstance by) {
        Object[] s = phaseShields.get(target.uid);
        return s != null && target.zone() == ZoneType.MONSTER_ZONE && target.isFaceUp() && (int) s[0] == target.incarnation()
                && (int) s[1] == state.turnNumber() && (s[2] == null || s[2] == state.phase()) && by != s[3];   // null : tout le tour
    }

    /** {@code target} ignore la carte {@code by} : Tenken, ou Dododo Bot pendant son attaque. */
    private int checkingLowerLevel = -1;   // uid de la cible en cours de vérification

    /** Qliphort : insensible à l'effet activé de {@code by}, monstre d'un Niveau/Rang d'origine inférieur au Niveau actuel. */
    private boolean lowerLevelShield(CardInstance target, CardInstance by) {
        if (by == target || !by.data.isMonster() || by.data.monster().isLink() || inPendulumZone(by) || target.zone() != ZoneType.MONSTER_ZONE
                || !anyDeclares(EffectParts.RestrictionKind.UNAFFECTED_BY_LOWER_LEVEL_ACTIVATIONS)) return false;
        int lower = by.data.monster().isXyz() ? by.data.monster().rank() : by.data.monster().level();
        // l'immunité ne peut pas être annulée par l'effet même auquel elle résiste (Effect Veiler) : on ne la revérifie pas en boucle
        if (checkingLowerLevel == target.uid) return lower < (target.originalAtk() == 1800 ? 4 : target.data.monster().level());
        if (checkingLowerLevel >= 0) return false;
        checkingLowerLevel = target.uid;
        try {
            return restricted(target, EffectParts.RestrictionKind.UNAFFECTED_BY_LOWER_LEVEL_ACTIVATIONS) && lower < effectiveLevel(target);
        } finally {
            checkingLowerLevel = -1;
        }
    }

    private final Map<Integer, int[]> ownShields = new HashMap<>();   // uid → {incarnation, joueur, uid de la carte exemptée} (A Wild Monster Appears!)

    private boolean ownShielded(CardInstance target, CardInstance by) {
        int[] s = ownShields.get(target.uid);
        return s != null && s[0] == target.incarnation() && target.zone() == ZoneType.MONSTER_ZONE && target.isFaceUp()
                && by.controller() == s[1] && by.uid != s[2] && (s.length < 4 || s[3] == state.turnNumber());
    }

    private boolean shieldedFrom(CardInstance target, CardInstance by) {
        return phaseShielded(target, by) || by != target && ownShielded(target, by) || by != target && (by.controller() != target.controller() && opponentImmune(target) || immuneFrom(target, by) || foreverShielded(target)
                || standOffs.containsKey(target.uid) && by.uid != standOffs.get(target.uid)[3] && standOffHolds(target));
    }

    private final Map<Integer, int[]> turnShields = new HashMap<>();         // uid → {incarnation, tour, restants}
    private final Map<Integer, Object[]> spellTrapShields = new HashMap<>();   // uid → {incarnation, tour, source} (Sonic Boom)

    private Object[] otherSpellTrapShield(CardInstance c) {
        Object[] s = spellTrapShields.get(c.uid);
        return s != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && (int) s[0] == c.incarnation()
                && (int) s[1] == state.turnNumber() ? s : null;
    }

    private final Map<Integer, Integer> foreverShields = new HashMap<>();   // uid → incarnation (Trifortressops)

    private final Map<Integer, Integer> lockedNegations = new HashMap<>();   // uid → incarnation (The Monarchs Awaken)

    /** Annulé ET insensible aux autres cartes : l'annulation tient malgré le bouclier. */
    private boolean lockedNegated(CardInstance c) {
        Integer life = lockedNegations.get(c.uid);
        return life != null && life == c.incarnation() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && !negationProof(c);
    }
    private final Map<Integer, int[]> standOffs = new HashMap<>();          // uid → {incarnation, partenaire, son incarnation, source}
    private final Map<Integer, Integer> extraSummoned = new HashMap<>();    // uid → incarnation, Invoqué depuis l'Extra Deck
    private final Map<Integer, Integer> deckSummoned = new HashMap<>();     // uid → incarnation, Invoqué Spécialement depuis le Deck
    private final int[] pendulumWardTurn = {-1, -1};                    // Pendulum Impenetrable : tour où ce joueur l'a activé
    private final Map<Integer, Object[]> summonMaterialData = new HashMap<>();   // uid → {incarnation, données des Matériels}

    private void noteMaterials(CardInstance m, java.util.Collection<CardData> materials) {
        summonMaterialData.put(m.uid, new Object[]{m.incarnation(), List.copyOf(materials)});
    }

    private boolean standOffHolds(CardInstance c) {
        int[] s = standOffs.get(c.uid);
        if (s == null || s[0] != c.incarnation()) return false;
        CardInstance o = state.card(s[1]);
        if (o != null && o.incarnation() == s[2] && standing(c) && standing(o)) return true;
        standOffs.remove(c.uid);
        standOffs.remove(s[1]);
        return false;
    }

    private static boolean standing(CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_UP_ATTACK;
    }

    private boolean foreverShielded(CardInstance c) {
        Integer life = foreverShields.get(c.uid);
        return life != null && life == c.incarnation() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp();
    }

    private int restrictions(CardInstance target, EffectParts.RestrictionKind kind) {
        return restrictions(target, kind, Set.of(), null);
    }

    /** {@code skip} : sources ignorées (bonus de Niveau effacés) ; {@code seen} reçoit les sources comptées. */
    private int restrictions(CardInstance target, EffectParts.RestrictionKind kind, Set<?> skip, Set<Object> seen) {
        int n = materialRule(target, kind) ? 1 : 0;
        for (Object[] f : floatingRestrictions)                  // « this turn » (A Feint Plan), même source partie
            if ((int) f[0] >= state.turnNumber() && f[1] == kind && !shieldedFrom(target, (CardInstance) f[3]) && !lowerLevelShield(target, (CardInstance) f[3])
                    && ((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], (int) f[4], List.of()), target)
                    && !ignoresTrapRule((CardInstance) f[3], target, kind) && !ignoresHoleTrap((CardInstance) f[3], target) && !ignoresSpellRule((CardInstance) f[3], (int) f[4], target, kind)
                    && !skip.contains(f)) {
                n++;
                if (seen != null) seen.add(f);
            }
        if (!anyDeclares(kind)) return n;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || !mayDeclare(src, kind)) continue;
            for (EffectDefinition e : effectsOf(src)) {
                if (e.restriction() == null || e.restriction().kind() != kind || effectsNegated(src)) continue;   // (annulation coûteuse : lue en dernier)
                if (shieldedFrom(target, src)) continue;
                if (src.data.isTrap() && !PLAYER_PROTECTIONS.contains(kind) && ignoresTraps(target)) continue;     // Wildheart
                if (e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), target)
                        && !ignoresSpellRule(src, src.controller(), target, kind)
                        && !skip.contains(src.uid + ":" + src.incarnation())) {
                    n++;
                    if (seen != null) seen.add(src.uid + ":" + src.incarnation());
                }
            }
        }
        return n;
    }

    /** Règles lues par {@link #ignoresSpell} lui-même : jamais filtrées (récursion). */
    private static final Set<EffectParts.RestrictionKind> SPELL_IMMUNITIES = java.util.EnumSet.of(EffectParts.RestrictionKind.UNAFFECTED_BY_SPELLS,
            EffectParts.RestrictionKind.UNAFFECTED_BY_OPPONENT_SPELLS, EffectParts.RestrictionKind.UNAFFECTED_BY_SOURCE_OPPONENT_SPELLS,
            EffectParts.RestrictionKind.UNAFFECTED_BY_TRAPS_AURA, EffectParts.RestrictionKind.UNAFFECTED_BY_OPPONENT_TRAPS);   // Infestation Pandemic : sa propre immunité aux Magies ne l'annule pas

    /** Horus LV6, The Legendary Fisherman… : la règle d'une Magie (Swords of Revealing Light) ne concerne pas un monstre insensible aux Magies. */
    private boolean ignoresSpellRule(CardInstance spell, int spellController, CardInstance target, EffectParts.RestrictionKind kind) {
        return spell != null && spell.data.isSpell() && target.zone() == ZoneType.MONSTER_ZONE && target.isFaceUp()
                && !SPELL_IMMUNITIES.contains(kind) && !PLAYER_PROTECTIONS.contains(kind) && ignoresSpell(spell, spellController, target);
    }

    /** Tenkabito Shien : la règle d'un Piège (Gravity Bind…) ne concerne pas un monstre insensible aux Pièges. */
    private boolean ignoresTrapRule(CardInstance trap, CardInstance target, EffectParts.RestrictionKind kind) {
        Object[] other = trap == null || !trap.data.isTrap() ? null : otherSpellTrapShield(target);
        if (other != null && other[2] != trap) return true;
        if (trap != null && trap.data.isTrap() && trap.controller() != target.controller() && target.zone() == ZoneType.MONSTER_ZONE
                && target.isFaceUp() && kind != EffectParts.RestrictionKind.UNAFFECTED_BY_OPPONENT_TRAPS
                && restricted(target, EffectParts.RestrictionKind.UNAFFECTED_BY_OPPONENT_TRAPS)) return true;
        return trap != null && trap != target && trap.data.isTrap() && target.zone() == ZoneType.MONSTER_ZONE && target.isFaceUp()
                && kind != EffectParts.RestrictionKind.UNAFFECTED_BY_TRAPS && (materialRule(target, EffectParts.RestrictionKind.UNAFFECTED_BY_TRAPS) || hasOwnRule(target, EffectParts.RestrictionKind.UNAFFECTED_BY_TRAPS))
                && restricted(target, EffectParts.RestrictionKind.UNAFFECTED_BY_TRAPS);
    }

    /**
     * Metalsilver Armor : ce monstre (Terrain, Cimetière ou banni face recto) ne peut pas être ciblé par un effet de
     * {@code effectPlayer}, parce qu'une carte face recto (non annulée) de l'ADVERSAIRE de ce joueur le protège.
     */
    private boolean shieldedFromOpponentOfSource(CardInstance c, int effectPlayer) {
        if (!c.data.isMonster()) return false;
        boolean place = c.zone() == ZoneType.MONSTER_ZONE || c.zone() == ZoneType.GRAVEYARD
                || (c.zone() == ZoneType.BANISHED && c.isFaceUp());
        if (!place) return false;
        for (Object[] f : floatingRestrictions)          // « ce tour » (Dark Fusion)
            if (f[1] == EffectParts.RestrictionKind.CANNOT_BE_TARGETED_BY_SOURCE_OPPONENT && (int) f[0] >= state.turnNumber() && (int) f[4] != effectPlayer
                    && ((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], (int) f[4], List.of()), c)) return true;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || src.controller() == effectPlayer || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.CANNOT_BE_TARGETED_BY_SOURCE_OPPONENT
                        && e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), c)) return true;
        }
        return false;
    }

    /**
     * Monstre face recto retourné face verso par un effet : ce qui s'appliquait à lui est perdu (modifications d'ATK/DEF,
     * y compris temporaires) ; ses Cartes d'Équipement seront détruites par la règle (vérification d'état), sans retirer
     * un bonus déjà effacé.
     */
    private void turnFaceDown(CardInstance c) {
        positionLocks.remove(c.uid);                        // « cannot change its battle position » : perdu face verso (EDOPro : RESET_TURN_SET)
        materialRules.remove(c.uid);                        // Matériels de Synchro : perdu face verso
        negatedVictims.remove(c.uid);                       // une annulation ne survit pas au retournement face verso
        levelThisTurn.remove(c.uid);
        attributeChanges.remove(c.uid);                     // l'Attribut changé se perd face verso
        cardCounters.remove(c.uid + ":" + NEW_ATTRIBUTE);
        cardCounters.remove(c.uid + ":" + EffectContext.ICE_COUNTER);
        tempMods.removeIf(m -> m[0] == c);
        tempRaces.remove(c.uid);
        finalAtk.remove(c.uid);
        finalDef.remove(c.uid);
        cardCounters.remove(c.uid + ":" + EffectContext.LEVEL_COUNTER);
        cardCounters.remove(c.uid + ":" + LEVEL_FIXED_KEY);
        cardCounters.remove(c.uid + ":" + LEVEL_FINAL_KEY);
        if (hasOwnRule(c, EffectParts.RestrictionKind.LEVEL_BECOMES_FOUR_IF_FREE)) cardCounters.remove(c.uid + ":" + NO_TRIBUTE_KEY);
        levelErased.remove(c.uid);
        silencedMonsters.remove(c.uid);        // Cyber Network : perdu face verso (RESET_TURN_SET)
        c.setNameOverride(null);                            // nom et effets copiés (Infernoid Decatron) : perdus face verso
        permanentNames.remove(c.uid);
        if (gainedEffects.containsKey(c.uid)) gainedEffects.get(c.uid).removeIf(g -> g.length == 3);   // les gains de Matériels Xyz restent
        cardCounters.keySet().removeIf(k -> k.startsWith(c.uid + ":eot:"));
        cardCounters.keySet().removeIf(k -> k.startsWith(c.uid + ":ban:"));      // Number 18 : noms choisis
        for (int[] eq : equipBonus.values()) if (eq[0] == c.uid) { eq[1] = 0; eq[2] = 0; }
        c.clearStatModifiers();
        cardCounters.put(c.uid + ":" + EffectContext.WAS_FACE_DOWN_COUNTER, new int[]{c.incarnation(), 1});
    }

    /** Le maillon est une Magie (un Piège) dont une cible encore là est protégée contre les Magies (les Pièges) qui la ciblent. */
    /** Effet de monstre qui cible seulement un monstre face recto protégé par NEGATE_TARGETING_MONSTER_EFFECTS. */
    private boolean monsterEffectTargetsProtected(ChainLink link) {
        if (!link.source().data.isMonster() || link.targetUids().size() != 1) return false;
        CardInstance t = state.card(link.targetUids().getFirst());
        boolean same = link.targetIncarnations().isEmpty() || (t != null && t.incarnation() == link.targetIncarnations().getFirst());
        return t != null && same && t.zone() == ZoneType.MONSTER_ZONE && t.isFaceUp()
                && restricted(t, EffectParts.RestrictionKind.NEGATE_TARGETING_MONSTER_EFFECTS);
    }

    /** Skill Prisoner : effet de monstre qui a ciblé, à l'activation, une carte protégée toujours la même sur le Terrain. */
    private boolean targetedUnderSkillPrisoner(ChainLink link) {
        if (!link.source().data.isMonster() || link.effect().type() == EffectType.CARD_ACTIVATION) return false;
        for (int i = 0; i < link.targetUids().size(); i++) {
            CardInstance t = state.card(link.targetUids().get(i));
            boolean same = link.targetIncarnations().size() <= i || (t != null && t.incarnation() == link.targetIncarnations().get(i));
            if (t != null && same && t.zone().isOnField() && restricted(t, EffectParts.RestrictionKind.NEGATE_MONSTER_EFFECTS_THAT_TARGETED))
                return true;
        }
        return false;
    }

    /** The End of Anubis : l'effet a été activé depuis le Cimetière, ou cible une carte qui s'y trouve encore. */
    private boolean graveyardEffectNegated(ChainLink link) {
        if (graveActivationNegationTurn == state.turnNumber() && graveyardLinks.contains(link.number())) return true;   // Silent Graveyard
        if (graveLockAttack != null && pendingAttack != null && graveLockAttack[1] == attackSerial
                && graveLockAttack[0] != link.controller() && graveyardLinks.contains(link.number())) return true;       // Dododo Warrior
        if (link.effect().type() == EffectType.TRIGGER && graveyardLinks.contains(link.number())
                && graveLockVictims.contains(link.source().uid)) return true;
        if (graveyardLinks.contains(link.number()) && link.source().data.isMonster()
                && restricted(link.source(), EffectParts.RestrictionKind.NEGATE_GRAVEYARD_MONSTER_EFFECTS)) return true;   // Gravekeeper's Shaman
        if (!ruleActive(EffectParts.RestrictionKind.NEGATE_GRAVEYARD_EFFECTS)) return false;
        if (graveyardLinks.contains(link.number())) return true;
        for (int i = 0; i < link.targetUids().size(); i++) {
            CardInstance t = state.card(link.targetUids().get(i));
            boolean same = link.targetIncarnations().size() <= i || (t != null && t.incarnation() == link.targetIncarnations().get(i));
            if (t != null && same && t.zone() == ZoneType.GRAVEYARD) return true;
        }
        return false;
    }

    /** Silent Graveyard : tour pendant lequel les effets activés depuis un Cimetière sont annulés. */
    private int graveActivationNegationTurn = -1;

    /** Maillons annulés par Mid Shield Gardna : numéro → Gardna. */
    private final Map<Integer, CardInstance> shieldedLinks = new HashMap<>();

    /** Activation d'une Magie dont la seule cible est un monstre face verso portant FACE_DOWN_NEGATES_TARGETING_SPELL (lu face verso), à l'activation. */
    private CardInstance faceDownSpellShield(ChainLink link) {
        if (!link.source().data.isSpell() || link.effect().type() != EffectType.CARD_ACTIVATION || link.targetUids().size() != 1) return null;
        CardInstance t = state.card(link.targetUids().getFirst());
        if (t == null || t.zone() != ZoneType.MONSTER_ZONE || t.isFaceUp()
                || (!link.targetIncarnations().isEmpty() && t.incarnation() != link.targetIncarnations().getFirst())) return null;
        for (EffectDefinition e : effectsOf(t))
            if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.FACE_DOWN_NEGATES_TARGETING_SPELL
                    && e.restriction().affected().test(new Ctx(t, t.controller(), List.of()), t)) return t;
        return null;
    }

    /** Magie qui cible une carte protégée par NEGATE_TARGETING_SPELLS_KEEP : annulée sans être détruite ; marque chaque protecteur. */
    private boolean keptSpellNegated(ChainLink link) {
        if (link.source().data.isMonster()) return false;
        EffectParts.RestrictionKind kind = link.source().data.isSpell() ? EffectParts.RestrictionKind.NEGATE_TARGETING_SPELLS_KEEP
                : EffectParts.RestrictionKind.NEGATE_TARGETING_TRAPS_KEEP;
        boolean negated = false;
        for (int i = 0; i < link.targetUids().size(); i++) {
            CardInstance t = state.card(link.targetUids().get(i));
            boolean same = link.targetIncarnations().size() <= i || (t != null && t.incarnation() == link.targetIncarnations().get(i));
            if (t == null || !same || !t.zone().isOnField() || !t.isFaceUp()) continue;
            for (CardInstance src : state.allCards()) {
                if (!src.zone().isOnField() || !src.isFaceUp() || effectsNegated(src)) continue;
                for (EffectDefinition e : effectsOf(src)) {
                    if (e.restriction() == null || e.restriction().kind() != kind) continue;
                    Ctx c = new Ctx(src, src.controller(), List.of());
                    if (!e.restriction().affected().test(c, t)) continue;
                    c.setCardCounter(src, "spell_negated", c.cardCounter(src, "spell_negated") + 1);
                    negated = true;
                }
            }
        }
        return negated;
    }

    private boolean targetsProtectedCard(ChainLink link) {
        CardInstance src = link.source();
        if (link.targetUids().isEmpty()) return false;
        if (pendulumWardTurn[DuelState.opponentOf(link.controller())] == state.turnNumber() && link.targetUids().stream()
                .map(state::card).anyMatch(t -> t != null && t.zone() == ZoneType.SPELL_TRAP_ZONE
                        && state.player(t.controller()).pendulumScales().contains(t))) return true;   // Pendulum Impenetrable
        for (int i = 0; i < link.targetUids().size(); i++) {                       // Arcana Force 0 - The Fool (monstres compris)
            CardInstance t = state.card(link.targetUids().get(i));
            boolean same = link.targetIncarnations().size() <= i || (t != null && t.incarnation() == link.targetIncarnations().get(i));
            if (t != null && same && t.zone().isOnField() && t.isFaceUp() && restricted(t, link.controller() == t.controller()
                    ? EffectParts.RestrictionKind.NEGATE_OWN_EFFECTS_TARGETING : EffectParts.RestrictionKind.NEGATE_OPPONENT_EFFECTS_TARGETING)) return true;
        }
        if (src.data.isMonster()) return false;
        EffectParts.RestrictionKind kind = src.data.isSpell() ? EffectParts.RestrictionKind.NEGATE_TARGETING_SPELLS
                : EffectParts.RestrictionKind.NEGATE_TARGETING_TRAPS;
        for (int i = 0; i < link.targetUids().size(); i++) {
            CardInstance t = state.card(link.targetUids().get(i));
            boolean same = link.targetIncarnations().size() <= i || (t != null && t.incarnation() == link.targetIncarnations().get(i));
            if (t != null && same && t.zone().isOnField() && t.isFaceUp() && (restricted(t, kind) || link.controller() != t.controller()
                    && restricted(t, EffectParts.RestrictionKind.NEGATE_TARGETING_OPPONENT_SPELL_TRAPS))) return true;
        }
        return false;
    }

    /** Les effets de {@code victim}, détruit au combat par {@code killer}, sont annulés (Dark Ruler Ha Des, Twin-Headed Wolf). */
    private boolean victimNegatedBy(CardInstance victim, CardInstance killer) {
        if (restricted(killer, EffectParts.RestrictionKind.NEGATE_BATTLE_VICTIMS)) return true;
        return victim.data.isMonster() && victim.data.monster().has(com.ygocraft.engine.card.MonsterAbility.FLIP)
                && restricted(killer, EffectParts.RestrictionKind.NEGATE_FLIP_BATTLE_VICTIMS);
    }

    /** Patrician of Darkness : {@code player} contrôle une carte face recto (non annulée) qui choisit les cibles adverses. */
    /** Monstres adverses que cet attaquant peut viser (Patrician of Darkness). */
    private List<Integer> patricianTargets(int player, CardInstance atk) {
        return state.player(DuelState.opponentOf(player)).monsters().stream().map(m -> m.uid)
                .filter(u -> attackError(player, atk, u) == null).toList();
    }

    private PendingDecision.SelectCards patricianQuestion(int player, List<Integer> legal) {
        int defender = DuelState.opponentOf(player);
        return new PendingDecision.SelectCards(defender, "ygocraft.select.patrician", legal,
                legal.stream().map(u -> state.card(u).isFaceUp() || state.card(u).controller() == defender
                        ? state.card(u).data.id() : 0L).toList(), 1, 1);
    }

    private boolean choosesAttackTargets(int player) {
        for (CardInstance src : state.allCards()) {
            if (src.controller() != player || !src.zone().isOnField() || !src.isFaceUp() || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.CHOOSES_OPPONENTS_ATTACK_TARGETS) return true;
        }
        return false;
    }

    /** Bad Reaction to Simochi : l'adversaire de {@code player} contrôle une carte face recto qui inverse ses gains de LP. */
    private boolean recoveryReversedFor(int player) {
        for (CardInstance src : state.allCards()) {
            if (src.controller() == player || !src.zone().isOnField() || !src.isFaceUp() || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.REVERSE_RECOVERY) return true;
        }
        return false;
    }

    /** Dommages de combat {joueur 0, joueur 1} que le calcul des dommages de l'attaque en cours infligerait maintenant. */
    private int[] predictedBattleDamage() {
        int[] out = new int[2];
        if (pendingAttack == null) return out;
        CardInstance atk = state.card(pendingAttack[0]);
        CardInstance def = pendingAttack[1] == Action.DeclareAttack.DIRECT ? null : state.card(pendingAttack[1]);
        if (atk == null || atk.zone() != ZoneType.MONSTER_ZONE || (def != null && def.zone() != ZoneType.MONSTER_ZONE)) return out;
        int attacker = atk.controller(), defender = DuelState.opponentOf(attacker);
        int a = attackStat(atk);
        if (def == null) out[defender] = a;
        else if (def.position().isAttack()) {
            int d = effectiveAtk(def);
            if (a > d) out[defender] = a - d; else if (a < d) out[attacker] = d - a;
        } else {
            int d = effectiveDef(def);
            if (a > d && piercing(atk)) out[defender] = a - d;
            else if (a < d) out[attacker] = d - a;
        }
        for (int p = 0; p < 2; p++) out[p] = halvedForOwn(p, out[p], atk, def);
        for (int n = restrictions(atk, EffectParts.RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT); n > 0; n--) out[defender] /= 2;
        if (def != null) for (int n = restrictions(def, EffectParts.RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT); n > 0; n--) out[attacker] /= 2;
        if (out[defender] > 0 && restricted(atk, EffectParts.RestrictionKind.BATTLE_DAMAGE_DEALT_IS_1000)) out[defender] = 1000;
        if (def == null && out[defender] > 0 && restricted(atk, EffectParts.RestrictionKind.DIRECT_ATTACK_DAMAGE_IS_400)) out[defender] = 400;
        if (def == null && out[defender] > 0 && restricted(atk, EffectParts.RestrictionKind.DIRECT_ATTACK_DAMAGE_IS_ORIGINAL_ATK)) out[defender] = originalAtk(atk);
        if (def != null && out[attacker] > 0 && restricted(def, EffectParts.RestrictionKind.BATTLE_DAMAGE_DEALT_IS_1000)) out[attacker] = 1000;
        out[attacker] *= battleDamageFactor(attacker, atk.uid);
        out[defender] *= battleDamageFactor(defender, atk.uid);
        for (int p = 0; p < 2; p++)
            if (battlerRule(p, EffectParts.RestrictionKind.REFLECT_BATTLE_DAMAGE) || reflecting(p)) { out[1 - p] += out[p]; out[p] = 0; }   // Swords Woman, Dimension Wall
        for (int p = 0; p < 2; p++) if (battlerRule(p, EffectParts.RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES)) out[p] = 0;   // Fighter
        if (noBattleDamageForAnyone()) { out[0] = 0; out[1] = 0; }                                             // Dragon Shield
        for (int p = 0; p < 2; p++) if (halvedBattleDamage[p] || halvedBattleTurn[p] == state.turnNumber() || halvedAllDamage[p] == state.turnNumber()) out[p] /= 2;
        for (int p = 0; p < 2; p++) if (noBattleDamage[p] || nextBattleDamageZero[p] == state.turnNumber()) out[p] = 0;   // Kuriboh…
        if (damageBlocked(defender, atk, true)) out[defender] = 0;                // Spirit Barrier, Hallowed Life Barrier
        if (def != null && damageBlocked(attacker, def, true)) out[attacker] = 0;
        if (restricted(atk, EffectParts.RestrictionKind.NO_BATTLE_DAMAGE_FROM)) out[defender] = 0;   // Tornado Wall
        if (restricted(atk, EffectParts.RestrictionKind.OPPONENT_TAKES_NO_DAMAGE_FROM)) out[defender] = 0;          // Neos Knight
        if (def != null && restricted(def, EffectParts.RestrictionKind.OPPONENT_TAKES_NO_DAMAGE_FROM)) out[attacker] = 0;
        for (int p = 0; p < 2; p++) if (shruggedOff(p, out[p])) out[p] = 0;
        return out;
    }

    /** Conditions de victoire spéciales (ex. Exodia : les 5 pièces en main). Les deux à la fois = match nul. */
    private void checkWinConditions() {
        boolean[] wins = new boolean[2];
        boolean[] exodia = new boolean[2];
        for (CardInstance c : state.allCards()) {
            if (c.zone() != ZoneType.HAND && !c.zone().isOnField()) continue;
            for (EffectDefinition e : effectsOf(c)) {
                int who = c.zone().isOnField() ? c.controller() : c.owner;
                if (e.winCondition() != null && e.winCondition().test(new Ctx(c, who, List.of()))) {
                    wins[who] = true;
                    if (EXODIA_WIN.equals(e.key())) exodia[who] = true;
                }
            }
        }
        // « exodia » : le client joue l'animation des 5 pièces (même règle, seule la raison diffère)
        if (wins[0] && wins[1]) state.endDuel(2, "special_win_both");
        else if (wins[0]) state.endDuel(0, exodia[0] ? "exodia" : "special_win");
        else if (wins[1]) state.endDuel(1, exodia[1] ? "exodia" : "special_win");
    }

    /** Clé de l'effet de victoire d'Exodia the Forbidden One (raison de fin « exodia »). */
    public static final String EXODIA_WIN = "exodia";

    private void banishLinked() {
        for (int[] l : List.copyOf(banishWithSource)) {
            CardInstance source = state.card(l[0]), m = state.card(l[2]);
            if (m == null || m.incarnation() != l[3] || m.zone() != ZoneType.MONSTER_ZONE) banishWithSource.remove(l);
            else if (source == null || source.incarnation() != l[1] || !source.zone().isOnField()) {
                banishWithSource.remove(l);
                new Ctx(m, m.controller(), List.of()).banish(m);
            }
        }
    }

    private void checkStateBased() {
        if (state.isOver()) return;
        if (!ownAtkGains.isEmpty()) loseOwnGains();
        if (!banishWithSource.isEmpty()) banishLinked();
        if (!zoneBlocks.isEmpty() || !conditionalBlocks.isEmpty()) refreshBlockedZones();           // ex. Ground Collapse annulée
        checkWinConditions();
        if (state.isOver()) return;
        // positions imposées : les monstres face recto concernés passent en défense (Dragon Capture Jar) ou en attaque
        for (CardInstance m : state.monstersOnField()) {
            if (m.isFaceUp() && m.position().isAttack() && !m.data.monster().isLink()
                    && restricted(m, EffectParts.RestrictionKind.FORCED_DEFENSE)) {
                m.setPosition(BattlePosition.FACE_UP_DEFENSE);
                events.add(new DuelEvent.PositionChanged(m.uid, BattlePosition.FACE_UP_DEFENSE, BattlePosition.FACE_UP_ATTACK));
            } else if (m.isFaceUp() && m.position().isDefense() && restricted(m, EffectParts.RestrictionKind.FORCED_ATTACK)
                    && !restricted(m, EffectParts.RestrictionKind.FORCED_DEFENSE)) {        // Final Attack Orders
                m.setPosition(BattlePosition.FACE_UP_ATTACK);
                events.add(new DuelEvent.PositionChanged(m.uid, BattlePosition.FACE_UP_ATTACK, BattlePosition.FACE_UP_DEFENSE));
            }
        }
        for (Map.Entry<Integer, int[]> en : List.copyOf(equipBonus.entrySet())) {
            CardInstance m = state.card(en.getValue()[0]);
            // m == null : le monstre est retourné dans le Deck (il a un nouvel uid)
            if (m == null || m.zone() != ZoneType.MONSTER_ZONE || !m.isFaceUp()) {   // détruit par la règle du jeu (pas par un effet)
                events.add(new DuelEvent.CardDestroyed(en.getKey(), false));
                lostTargetRule = true;
                try { moveCard(state.card(en.getKey()), ZoneType.GRAVEYARD, -1); } finally { lostTargetRule = false; }
            }
        }
        removeUnsupportedCards();
        for (CardInstance m : state.monstersOnField()) {             // Supervise : le Gemini équipé est « réveillé »
            if (m.isNormalOnField()) {                                // Noble Knight Medraut : équipé d'une « Noble Arms »
                m.setEquipAwakened(state.allCards().stream().anyMatch(eq -> eq.isFaceUp() && eq.zone() == ZoneType.SPELL_TRAP_ZONE
                        && eq.data.isSpell() && eq.data.name().contains("Noble Arms") && equipBonus.containsKey(eq.uid) && equipBonus.get(eq.uid)[0] == m.uid));
                continue;
            }
            if (!m.isGemini()) continue;
            boolean awake = false;
            for (Map.Entry<Integer, int[]> en : equipBonus.entrySet()) {
                CardInstance eq = en.getValue()[0] == m.uid ? state.card(en.getKey()) : null;
                if (eq != null && eq.isFaceUp() && eq.zone().isOnField()
                        && hasOwnRule(eq, EffectParts.RestrictionKind.AWAKENS_EQUIPPED_GEMINI) && !effectsNegated(eq)) awake = true;
            }
            m.setEquipAwakened(awake);
        }
        for (int p = 0; p < 2; p++) {                                // « You can only control 1 face-up … » : les autres sont détruits
            Set<Long> seen = new HashSet<>();
            List<CardInstance> mine = new ArrayList<>(state.player(p).monsters());
            state.player(p).spellTraps().stream().filter(c -> !mine.contains(c)).forEach(mine::add);   // monstre devenu Équipement (ZW)
            mine.sort(java.util.Comparator.comparingInt(CardInstance::turnPlaced));
            for (CardInstance m : mine) {
                if (!m.isFaceUp() || !hasOwnRule(m, EffectParts.RestrictionKind.UNIQUE_FACE_UP)) continue;
                if (!seen.add(m.data.id())) {
                    events.add(new DuelEvent.CardDestroyed(m.uid, false));
                    moveCard(m, ZoneType.GRAVEYARD, -1);
                }
            }
        }
        Set<Long> onField = new HashSet<>();                          // « There can only be 1 face-up … on the field »
        List<CardInstance> everyone = new ArrayList<>(state.monstersOnField());
        everyone.sort(java.util.Comparator.comparingInt(CardInstance::turnPlaced));
        for (CardInstance m : everyone)
            if (m.isFaceUp() && hasOwnRule(m, EffectParts.RestrictionKind.UNIQUE_ON_FIELD) && !onField.add(m.data.id())) {
                events.add(new DuelEvent.CardDestroyed(m.uid, false));
                moveCard(m, ZoneType.GRAVEYARD, -1);
            }
        List<CardInstance> owned = new ArrayList<>();                 // « You can only control 1 "Kaiju" monster »
        // celui qui vient de l'autre côté (contrôle pris) est l'excédent : les monstres restés chez leur propriétaire d'abord
        for (CardInstance m : everyone.stream().sorted(java.util.Comparator.comparing((CardInstance c) -> c.controller() != c.owner)).toList()) {
            if (!m.zone().isOnField() || !m.isFaceUp() || !hasOwnRule(m, EffectParts.RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD_PER_PLAYER)) continue;
            if (owned.stream().anyMatch(k -> k.controller() == m.controller()
                    && ownRuleAllows(m, EffectParts.RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD_PER_PLAYER, k))) {
                moveCard(m, ZoneType.GRAVEYARD, -1);                     // envoyé par la règle, pas détruit
            } else owned.add(m);
        }
        List<CardInstance> kept = new ArrayList<>();                  // « There can only be 1 "X" monster on the field »
        for (CardInstance m : everyone) {
            if (!m.zone().isOnField() || !m.isFaceUp() || !hasOwnRule(m, EffectParts.RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD)) continue;
            if (kept.stream().anyMatch(k -> ownRuleAllows(m, EffectParts.RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD, k))) {
                events.add(new DuelEvent.CardDestroyed(m.uid, false));
                moveCard(m, ZoneType.GRAVEYARD, -1);
            } else kept.add(m);
        }
        for (Map.Entry<Integer, Object[]> en : List.copyOf(controlLinks.entrySet())) {     // Charmers : « while face-up »
            CardInstance src = state.card(en.getKey());
            if (en.getValue().length > 3 && (src == null || !src.zone().isOnField() || !src.isFaceUp())) releaseControl(en.getKey());
        }
        enforceBrainwashing();
        enforceRivalry();
        syncDecksTurnedOver();
        boolean l0 = state.player(0).lifePoints() <= 0, l1 = state.player(1).lifePoints() <= 0;
        if (l0 && l1) state.endDuel(2, "both_lp_zero");
        else if (l0) state.endDuel(1, "lp_zero");
        else if (l1) state.endDuel(0, "lp_zero");
    }

    private List<DuelEvent> flush() {
        List<DuelEvent> out = List.copyOf(events);
        events.clear();
        stepBreaks.clear();
        triggerScan = 0;
        return out;
    }

    /** Effets de la carte : aucun si elle est déguisée en Monstre Normal (Magical Hats). */
    private boolean checkingGemini;

    /** Superalloy Beast Raptinus : les Gemini du Terrain ne sont plus endormis. */
    private boolean geminiAwakenedByRule() {
        if (checkingGemini) return false;                            // pendant qu'on demande si Raptinus est annulé
        checkingGemini = true;
        try {
            for (CardInstance o : state.monstersOnField())
                if (o.isFaceUp() && scripts.declares(o.data.id(), EffectParts.RestrictionKind.GEMINI_MONSTERS_HAVE_EFFECTS)
                        && !effectsNegated(o)) return true;
            return false;
        } finally {
            checkingGemini = false;
        }
    }

    /** Gemini sans ses effets : endormi, et aucun Raptinus sur le Terrain. */
    private boolean dormant(CardInstance c) {
        return c.isDormantGemini() && (c.zone() != ZoneType.MONSTER_ZONE || !c.isGemini() || !geminiAwakenedByRule());
    }

    /** Effets de la carte : aucun si elle est déguisée en Monstre Normal (Magical Hats). */
    private static final String BORROWED = "borrowed_";

    /** uid → incarnation d'une carte dont l'activation ou l'Invocation vient d'être annulée. */
    private final Map<Integer, Integer> annulled = new HashMap<>();

    /** Activation d'Échelle annulée : la carte ira au Cimetière, pas dans l'Extra Deck. */
    private void annulScale(ChainLink link) {
        if (link.effect().key().equals(SCALE_KEY)) annulled.put(link.source().uid, link.source().incarnation());
    }

    public static final String SCALE_KEY = "pendulum_scale", PEND = "pend_";
    private static final EffectDefinition DEFAULT_SCALE = EffectDefinition.builder(SCALE_KEY, EffectType.CARD_ACTIVATION).resolve(ctx -> {}).build();

    private static boolean isPendulumCard(CardInstance c) { return c.isPendulumCard(); }

    private static boolean inPendulumZone(CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.sequence() >= PlayerState.PENDULUM_LEFT && isPendulumCard(c);
    }

    /** Carte Magie pour une activation : Magie, ou monstre Pendule activé comme Échelle. */
    private static boolean spellCard(CardInstance c, EffectDefinition e) { return c.data.isSpell() || e != null && e.key().equals(SCALE_KEY); }

    /** Effets d'un Pendule selon sa zone : « pend_ » en zone Pendule seulement, les effets de monstre ailleurs. */
    private static boolean pendulumGate(CardInstance c, EffectDefinition e) {
        if (!isPendulumCard(c)) return true;
        if (e.key().equals(SCALE_KEY)) return c.zone() == ZoneType.HAND;
        return e.key().startsWith(PEND) == inPendulumZone(c);
    }

    private List<EffectDefinition> effectsOf(CardInstance c) {
        List<EffectDefinition> all = allEffectsOf(c);
        if (!isPendulumCard(c)) return all;
        List<EffectDefinition> out = new ArrayList<>(all.stream().filter(e -> pendulumGate(c, e)).toList());
        if (c.zone() == ZoneType.HAND && out.stream().noneMatch(e -> e.key().equals(SCALE_KEY))) out.add(DEFAULT_SCALE);
        return out;
    }

    /** « This card's Pendulum Scale becomes N until the end of this turn » : uid → {incarnation, tour, Échelle, annulable}. */
    private final Map<Integer, int[]> scaleOverrides = new HashMap<>();

    /** Échelle Pendule actuelle (« pend_scale4 » : l'Échelle devient 4 tant que sa condition est vraie). */
    /** « Increase / Reduce this card's Pendulum Scale by N » (D/D Savant) : uid → {incarnation, décalage}, tant qu'il reste là. */
    private final Map<Integer, int[]> scaleShifts = new HashMap<>();

    private final Map<Integer, int[]> scaleTurnShifts = new HashMap<>();   // uid → {incarnation, tour, décalage}

    private int scaleOf(CardInstance c) {
        int[] turn = scaleTurnShifts.get(c.uid);
        int plus = turn != null && turn[0] == c.incarnation() && turn[1] == state.turnNumber() && inPendulumZone(c) ? turn[2] : 0;
        return plus + scaleBeforeTurnShift(c);
    }

    private int scaleBeforeTurnShift(CardInstance c) {
        int[] set = scaleOverrides.get(c.uid);
        if (set != null && set[0] == c.incarnation() && set[1] == state.turnNumber() && inPendulumZone(c)
                && !(set[3] == 1 && effectsNegated(c))) return set[2];
        if (inPendulumZone(c) && !effectsNegated(c))
            for (EffectDefinition e : effectsOf(c))
                if (e.key().equals(PEND + "scale4") && e.condition().test(new Ctx(c, c.controller(), List.of()))) return 4;
        int[] shift = scaleShifts.get(c.uid);
        return c.printedCard().monster().pendulumScale()
                + (shift != null && shift[0] == c.incarnation() && inPendulumZone(c) && !effectsNegated(c) ? shift[1] : 0);
    }

    private List<EffectDefinition> allEffectsOf(CardInstance c) {
        if (graveSpellUsable(c)) return scripts.effectsOf(c.data.id()).stream().filter(e -> e.type() == EffectType.CARD_ACTIVATION)
                .map(EffectDefinition::fromGraveyard).toList();
        if (c.isDisguised() && !c.isTrapMonster()) return List.of();           // un Piège-Monstre garde ses effets
        List<EffectDefinition> all = List.copyOf(c.scriptEffects(scripts));
        if (c.isCopying()) {                                                   // « keep_… » : les effets que la copie ne remplace pas
            List<EffectDefinition> kept = scripts.effectsOf(c.printedCard().id()).stream().filter(e -> e.key().startsWith("keep_")).toList();
            if (!kept.isEmpty()) all = java.util.stream.Stream.concat(all.stream(), kept.stream()).toList();
        }
        // Gemini endormi : seuls les restes d'un effet déjà appliqué (clés « linger_… ») existent
        if (dormant(c)) return all.stream().filter(e -> e.key().startsWith("linger_")).toList();
        List<long[]> gained = gainedEffects.get(c.uid);                          // Elemental HERO Divine Neos
        if (gained == null) return all;
        List<EffectDefinition> more = new ArrayList<>(all);
        for (long[] g : gained)
            if (g.length == 4 && g[3] == 2) {                                 // Legendary Knight Hermos : remplacement
                if (g[0] != c.incarnation() || state.turnNumber() > g[1]) continue;
                more.removeIf(o -> o.key().startsWith(REPLACEABLE));
                scripts.effectsOf(g[2]).stream().filter(e -> e.summonProcedure() == null)
                        .map(e -> more.stream().anyMatch(o -> o.key().equals(e.key())) ? e.withKey(e.key() + "_copy") : e)
                        .forEach(more::add);
            } else if (g[0] == c.incarnation() && (g[1] == state.turnNumber() || g[1] == -1)) {   // -1 : tant qu'il reste sur le Terrain
                if (g.length > 4) scripts.effectsOf(g[2]).stream().filter(e -> e.key().startsWith(XYZ_GAIN))
                        .map(e -> e.withKey(e.key() + "_" + g[4])).forEach(more::add);
                else if (g.length > 3)                                          // Majestic Star : effets activés seulement
                    scripts.effectsOf(g[2]).stream().filter(e -> e.summonProcedure() == null && e.type().isActivated()
                            && e.type() != EffectType.CARD_ACTIVATION).map(e -> e.withKey(BORROWED + e.key())).forEach(more::add);
                else scripts.effectsOf(g[2]).stream().filter(e -> e.summonProcedure() == null
                        && more.stream().noneMatch(o -> o.key().equals(e.key()))).forEach(more::add);
            }
        return more;
    }

    private static final String REPLACEABLE = "replaceable_";

    /** Compteur d'une Magie du Cimetière dont l'effet s'activera de là au prochain tour de son propriétaire : n° du tour (Diamond Dude). */
    public static final String USABLE_FROM_GRAVE_KEY = "usable_from_grave";

    /** Effet d'Ignition qui s'active depuis le Cimetière de son propriétaire (clé « grave_… », Phoenix Blade). */
    private boolean hasGraveEffect(CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && effectsOf(c).stream()
                .anyMatch(e -> (e.type() == EffectType.IGNITION || e.type() == EffectType.QUICK) && e.key().startsWith("grave_"));
    }

    private boolean graveSpellUsable(CardInstance c) {
        if (c.zone() != ZoneType.GRAVEYARD || !c.data.isSpell() || state.turnPlayer() != c.owner) return false;
        int[] v = cardCounters.get(c.uid + ":" + USABLE_FROM_GRAVE_KEY);
        return v != null && v[0] == c.incarnation() && state.turnNumber() > v[1] && state.turnNumber() <= v[1] + 2;
    }

    /** Compteur d'un Jeton qui a toujours l'ATK, la DEF, le Niveau, le Type et l'Attribut d'un autre monstre : uid + 1 (Option Token). */
    public static final String MIRROR_KEY = "mirror";

    /** Le monstre face recto que copie ce Jeton, sinon null. */
    private CardInstance mirrored(CardInstance c) {
        if (!c.isToken() || c.zone() != ZoneType.MONSTER_ZONE) return null;
        int[] v = cardCounters.get(c.uid + ":" + MIRROR_KEY);
        CardInstance m = v == null || v[0] != c.incarnation() ? null : state.card(v[1] - 1);
        return m != null && !m.isToken() && m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp() ? m : null;
    }

    private boolean chain(CardInstance c, String key) {
        return state.chain().links().stream().anyMatch(l -> l.source() == c && l.effect().key().equals(key));
    }

    private EffectDefinition effect(CardInstance c, String key) {
        if (c.isDisguised() && !c.isTrapMonster()) return null;
        if (graveSpellUsable(c) || key.startsWith(BORROWED)) return effectsOf(c).stream().filter(e -> e.key().equals(key)).findFirst().orElse(null);
        if (dormant(c) && !key.startsWith("linger_")) return null;
        var s = scripts.get(c.data.id());
        EffectDefinition own = s == null ? null : s.effect(key);
        if (key.equals(SCALE_KEY)) return isPendulumCard(c) && c.zone() == ZoneType.HAND ? own != null ? own : DEFAULT_SCALE : null;
        if (own != null && !pendulumGate(c, own) && !chain(c, key)) return null;
        return own != null || !gainedEffects.containsKey(c.uid) ? own
                : effectsOf(c).stream().filter(e -> e.key().equals(key)).findFirst().orElse(null);
    }

    private ActivatableEffect describe(CardInstance c, EffectDefinition e, int player) {
        Ctx ctx = new Ctx(c, player, List.of());
        if (e.targeting().afterCost()) return new ActivatableEffect(c.uid, e.key(), 0, 0, List.of());   // demandées après le coût
        List<Integer> cands = e.targeting().required()
                ? e.targeting().candidates(ctx).stream().map(x -> x.uid).toList() : List.of();
        if (e.targeting().setRule() != null && e.targeting().min() == 2 && e.targeting().max() == 2) {
            List<Integer> all = cands;              // ne surligner que les cartes qui ont un partenaire possible (Vylon Stigma)
            cands = all.stream().filter(a -> all.stream().anyMatch(b -> !a.equals(b)
                    && e.targeting().setAllowed(ctx, List.of(state.card(a), state.card(b))))).toList();
        }
        return new ActivatableEffect(c.uid, e.key(), e.targeting().min(), e.targeting().max(), cands);
    }

    // ---------------------------------------------------------------- stats continues

    /** Forbidden Scripture : n° d'attaque où les autres effets du Terrain sont annulés, et la carte qui les annule. */
    private int scriptureAttack = -1, scriptureUid = -1;

    private boolean scriptureActive() { return pendingAttack != null && scriptureAttack == attackSerial && state.battleStep() == BattleStep.DAMAGE; }

    private boolean originalStatsBattle(CardInstance c) {
        return scriptureActive() && state.damageTiming() == DamageStepTiming.CALCULATION
                && (pendingAttack[0] == c.uid || pendingAttack[1] == c.uid);
    }

    public int effectiveAtk(CardInstance c) {
        if (originalStatsBattle(c)) return originalAtk(c);
        return statsSwapped(c) ? unswappedDef(c) : unswappedAtk(c);
    }

    private int unswappedAtk(CardInstance c) {
        if (mirrored(c) != null) return effectiveAtk(mirrored(c));       // Option Token
        if (c.zone() == ZoneType.MONSTER_ZONE && restricted(c, EffectParts.RestrictionKind.ATK_BECOMES_ZERO)) return 0;   // Water Dragon
        if (c.zone() == ZoneType.MONSTER_ZONE && restricted(c, EffectParts.RestrictionKind.STATS_BECOME_100)) return 100;  // Darkworld Shackles
        if (c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && hasOwnRule(c, EffectParts.RestrictionKind.STATS_FIXED)
                && !effectsNegated(c)) return originalAtk(c);
        FinalStat fin = finalStat(c, true);                          // Triangle Ecstasy Spark, Cybernetic Magician
        if (fin != null) return withFinal(c, fin, true);
        int added = auraBonus(c, true, Set.of()) - negatedEquipBonus(c, true, Set.of()) + plus500(c);
        int atk = Math.max(0, statsReversed() ? originalAtk(c) - c.atkModifier() - added : Math.max(0, originalAtk(c) + c.atkModifier()) + added);
        if (c.zone() == ZoneType.MONSTER_ZONE)                       // Cyber Blader puis Mirror Wall (arrondi au supérieur)
            for (int n = restrictions(c, EffectParts.RestrictionKind.DOUBLE_ATK); n > 0; n--) atk *= 2;
        if (c.zone() == ZoneType.MONSTER_ZONE)
            for (int n = restrictions(c, EffectParts.RestrictionKind.HALVE_ATK); n > 0; n--) atk = (atk + 1) / 2;
        return atk;
    }
    private int plus500(CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE ? 500 * restrictions(c, EffectParts.RestrictionKind.STATS_PLUS_500) : 0;
    }

    /** Super Crashbug : ATK et DEF actuelles échangées (deux échanges s'annulent). */
    private boolean statsSwapped(CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && restrictions(c, EffectParts.RestrictionKind.SWAP_STATS) % 2 == 1;
    }

    /** ATK d'origine pour les effets : remplacée par un effet (Adhesion Trap Hole…), ou 200 contre Cat's Ear Tribe. */
    public int originalAtk(CardInstance c) { return originalStat(c, true) + catsEarDelta(c); }

    /** ATK/DEF d'origine : posée par un effet (la dernière), sinon la règle continue de la carte (Lost Guardian), sinon imprimée. */
    /** Ojama Country : ATK et DEF d'origine échangées (deux cartes de ce genre s'annulent). */
    private boolean originalsSwapped(CardInstance c) {
        var kind = EffectParts.RestrictionKind.SWAP_ORIGINAL_STATS;
        if (c.zone() != ZoneType.MONSTER_ZONE || !anyDeclares(kind)) return false;
        boolean swapped = false;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || !mayDeclare(src, kind) || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.SWAP_ORIGINAL_STATS
                        && e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), c)) swapped = !swapped;
        }
        return swapped;
    }

    private int originalStat(CardInstance c, boolean atk) {
        return unswappedOriginalStat(c, atk != originalsSwapped(c));
    }

    private int unswappedOriginalStat(CardInstance c, boolean atk) {
        if (!c.originalReplaced(atk) && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()) {
            Integer own = originalFrom(c, c, atk);
            if (own != null) return own;
            for (Map.Entry<Integer, int[]> en : equipBonus.entrySet()) {      // Inzektor Giga-Mantis : posée par l'Équipement
                CardInstance eq = en.getValue()[0] == c.uid ? state.card(en.getKey()) : null;
                Integer given = eq != null && eq.zone().isOnField() && eq.isFaceUp() ? originalFrom(eq, c, atk) : null;
                if (given != null) return given;
            }
        }
        return atk ? c.originalAtk() : c.originalDef();
    }

    /** ATK/DEF d'origine que la règle continue de {@code src} donne à {@code c}, sinon null. */
    private Integer originalFrom(CardInstance src, CardInstance c, boolean atk) {
        if (shieldedFrom(c, src)) return null;
        for (EffectDefinition e : effectsOf(src)) {
            if (e.scalingAura() == null || !e.scalingAura().original()) continue;
            var fn = atk ? e.scalingAura().atk() : e.scalingAura().def();
            Ctx ctx = new Ctx(src, src.controller(), List.of());
            if (fn != null && e.scalingAura().affected().test(ctx, c) && !effectsNegated(src)) return Math.max(0, fn.applyAsInt(ctx));
        }
        return null;
    }

    private FinalStat finalStat(CardInstance c, boolean atk) {
        FinalStat f = (atk ? finalAtk : finalDef).get(c.uid);
        return f != null && f.incarnation() == c.incarnation() && (f.turn() < 0 || f.turn() >= state.turnNumber())
                && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() ? f : null;
    }

    private int withFinal(CardInstance c, FinalStat f, boolean atk) {
        int later = (atk ? c.atkModifier() : c.defModifier()) - f.permanent() - datedMods(c, atk, f.mods());
        return Math.max(0, f.value() + later + auraBonus(c, atk, f.sources()) - negatedEquipBonus(c, atk, f.mods()));
    }

    /** Somme des modifications temporaires et des bonus d'Équipement de {@code c} qui sont dans {@code among} ({@code null} = tous). */
    private int datedMods(CardInstance c, boolean atk, Set<Object> among) {
        int sum = 0;
        for (Object[] m : tempMods)
            if (m[0] == c && !(m[2] instanceof int[]) && (Integer) m[1] == c.incarnation() && (among == null || among.contains(m))) sum += (Integer) m[atk ? 2 : 3];
        for (int[] eq : equipBonus.values())
            if (eq[0] == c.uid && (among == null || among.contains(eq))) sum += eq[atk ? 1 : 2];
        return sum;
    }

    private void setFinal(CardInstance c, int value, boolean atk) { setFinal(c, value, atk, state.turnNumber()); }

    private void setFinal(CardInstance c, int value, boolean atk, int turn) {
        if (atk && turn < 0) ownAtkGains.remove(c.uid);                    // ATK fixée pour de bon : les gains d'avant n'existent plus
        Set<Object> mods = new HashSet<>(tempMods);
        mods.addAll(equipBonus.values());
        Set<List<Integer>> sources = new HashSet<>();
        for (CardInstance s : state.allCards()) if (s.zone().isOnField() && s.isFaceUp()) sources.add(List.of(s.uid, s.incarnation()));
        (atk ? finalAtk : finalDef).put(c.uid, new FinalStat(c.incarnation(), turn, value,
                (atk ? c.atkModifier() : c.defModifier()) - datedMods(c, atk, null), mods, sources));
    }

    /** Cat's Ear Tribe : pendant le Damage Step du tour de {@code c}, son ATK d'origine vaut 200 contre ce monstre. */
    private int catsEarDelta(CardInstance c) {
        if (pendingAttack == null || state.damageTiming() == null || c.zone() != ZoneType.MONSTER_ZONE || state.turnPlayer() != c.controller())
            return 0;
        int other = c.uid == pendingAttack[0] ? pendingAttack[1] : c.uid == pendingAttack[1] ? pendingAttack[0] : -1;
        CardInstance o = other < 0 || other == Action.DeclareAttack.DIRECT ? null : state.card(other);
        if (o == null || o.zone() != ZoneType.MONSTER_ZONE || !o.isFaceUp() || o.controller() == c.controller()
                || !restricted(o, EffectParts.RestrictionKind.BATTLER_ORIGINAL_ATK_200)) return 0;
        return 200 - originalStat(c, true);
    }

    public int effectiveDef(CardInstance c) {
        if (originalStatsBattle(c)) return originalStat(c, false);
        return statsSwapped(c) ? unswappedAtk(c) : unswappedDef(c);
    }

    private int unswappedDef(CardInstance c) {
        if (mirrored(c) != null) return effectiveDef(mirrored(c));
        if (c.zone() == ZoneType.MONSTER_ZONE && restricted(c, EffectParts.RestrictionKind.STATS_BECOME_100)) return 100;
        if (c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && hasOwnRule(c, EffectParts.RestrictionKind.STATS_FIXED)
                && !effectsNegated(c)) return originalStat(c, false);
        FinalStat fin = finalStat(c, false);
        if (fin != null) return withFinal(c, fin, false);
        int added = auraBonus(c, false, Set.of()) - negatedEquipBonus(c, false, Set.of()) + plus500(c);
        int def = originalStat(c, false);
        def = Math.max(0, statsReversed() ? def - c.defModifier() - added : Math.max(0, def + c.defModifier()) + added);
        if (c.zone() == ZoneType.MONSTER_ZONE)
            for (int n = restrictions(c, EffectParts.RestrictionKind.HALVE_DEF); n > 0; n--) def = (def + 1) / 2;
        if (c.zone() == ZoneType.MONSTER_ZONE)
            def = Math.max(0, def - restrictions(c, EffectParts.RestrictionKind.LOSES_ORIGINAL_DEF) * originalStat(c, false));
        return def;
    }

    /** Reverse Trap ce tour : ce qui s'ajoute à l'ATK / DEF se soustrait, et inversement. */
    private boolean statsReversed() {
        for (Object[] f : floatingRestrictions)
            if (f[1] == EffectParts.RestrictionKind.STAT_CHANGES_REVERSED && (int) f[0] >= state.turnNumber()) return true;
        return false;
    }

    /**
     * Bonus d'Équipements dont les effets sont annulés (Imperial Order, Armored Glass…), ou de Magies d'Équipement sur un
     * monstre insensible aux Magies : retirés des stats affichées.
     */
    private int negatedEquipBonus(CardInstance monster, boolean atk, Set<Object> except) {
        int sum = 0;
        for (Map.Entry<Integer, int[]> en : equipBonus.entrySet()) {
            if (en.getValue()[0] != monster.uid || except.contains(en.getValue())) continue;
            CardInstance eq = state.card(en.getKey());
            if (eq != null && eq.zone().isOnField() && (effectsNegated(eq)        // ou monstre insensible aux Magies (Non-Spellcasting Area)
                    || shieldedFrom(monster, eq) || ignoresSpell(eq, eq.controller(), monster)))
                sum += atk ? en.getValue()[1] : en.getValue()[2];
        }
        return sum;
    }

    /**
     * Le monstre ignore les effets de cette carte Magie contrôlée par {@code spellController} : insensible à toutes les
     * Magies (Non-Spellcasting Area, Deepsea Warrior), ou seulement à celles de l'adversaire de son contrôleur
     * (Metallizing Parasite - Lunatite).
     */
    private boolean ignoresSpell(CardInstance spell, int spellController, CardInstance monster) {
        if (spell == monster) return false;
        if (spellController != monster.controller() && opponentImmune(monster)) return true;
        Object[] other = otherSpellTrapShield(monster);                       // Sonic Boom : tout sauf sa source
        if (other != null) return other[2] != spell && (spell.data.isSpell() || spell.data.isTrap());
        if (spell.data.isTrap()) return ignoresTraps(monster)                  // Elemental HERO Wildheart
                || spellController != monster.controller() && restricted(monster, EffectParts.RestrictionKind.UNAFFECTED_BY_OPPONENT_TRAPS);
        if (!spell.data.isSpell() && !inPendulumZone(spell)) return false;      // en zone Pendule : effet de Magie
        if (immuneFrom(monster, spell)) return true;
        return restricted(monster, EffectParts.RestrictionKind.UNAFFECTED_BY_SPELLS)
                || spellController != monster.controller() && restricted(monster, EffectParts.RestrictionKind.UNAFFECTED_BY_OPPONENT_SPELLS)
                || restrictedBySourceOpponent(monster, spellController, EffectParts.RestrictionKind.UNAFFECTED_BY_SOURCE_OPPONENT_SPELLS);
    }

    private boolean checkingOpponentImmunity;

    /** Stellarknight Alpha : ce monstre est insensible aux effets des cartes de l'adversaire de son contrôleur. */
    private boolean opponentImmune(CardInstance c) {
        if (checkingOpponentImmunity || c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()
                || !anyDeclares(EffectParts.RestrictionKind.UNAFFECTED_BY_OPPONENT_CARDS)
                && floatingRestrictions.stream().noneMatch(f -> f[1] == EffectParts.RestrictionKind.UNAFFECTED_BY_OPPONENT_CARDS)) return false;
        checkingOpponentImmunity = true;   // restricted() relit shieldedFrom
        try { return restricted(c, EffectParts.RestrictionKind.UNAFFECTED_BY_OPPONENT_CARDS); }
        finally { checkingOpponentImmunity = false; }
    }

    /** Lone Wolf : le monstre ignore les effets des monstres de l'adversaire de son contrôleur. */
    private boolean ignoresMonster(CardInstance source, int sourceController, CardInstance target) {
        if (inPendulumZone(source)) return false;
        if (source.data.isMonster() && source != target && immuneFrom(target, source)) return true;
        if (source != target && sourceController != target.controller() && opponentImmune(target)) return true;
        if (source.data.isMonster() && source.data.monster().isXyz() && source != target
                && restricted(target, EffectParts.RestrictionKind.UNAFFECTED_BY_XYZ_MONSTERS)) return true;   // Xyz Avenger
        return source.data.isMonster() && source != target && (sourceController != target.controller()
                && restricted(target, EffectParts.RestrictionKind.UNAFFECTED_BY_OPPONENT_MONSTER_EFFECTS)
                || restricted(target, EffectParts.RestrictionKind.UNAFFECTED_BY_OTHER_MONSTER_EFFECTS));      // Evilswarm Thanatos
    }

    private int straightAttack = -1;  // Heroic Advance : attackSerial qui va droit au calcul des dommages
    private int[] immuneAttack;       // Dododo Bot : {uid, attackSerial}
    private int[] graveLockAttack;    // Dododo Warrior : {contrôleur de l'attaquant, attackSerial}
    private final Set<Integer> graveLockVictims = new HashSet<>();

    /** Insensible aux autres cartes pendant son attaque, jusqu'à la fin de la Damage Step. */
    private boolean immuneNow(CardInstance c) {
        return immuneToAll(c) || immuneAttack != null && pendingAttack != null && immuneAttack[0] == c.uid
                && (pendingAttack[0] == c.uid || pendingAttack[1] == c.uid)
                && immuneAttack[1] == attackSerial;
    }

    private boolean checkingImmunity;
    private final Map<Integer, Integer> immuneSince = new HashMap<>();   // uid → incarnation : immunité acquise, plus annulable

    /**
     * Gravekeeper's Heretic : insensible à toutes les autres cartes tant que sa condition est vraie. L'immunité ne naît que
     * si ses effets ne sont pas annulés à ce moment-là ; acquise, elle bloque les annulations suivantes (EDOPro).
     */
    /** La définition « insensible sauf … » dont la condition est vraie, sinon null. */
    private EffectDefinition exemption(CardInstance c) {
        for (EffectDefinition e : effectsOf(c))
            if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.UNAFFECTED_BY_OTHER_CARDS_EXCEPT
                    && e.condition().test(new Ctx(c, c.controller(), List.of()))) return e;
        return null;
    }

    /** Insensible à {@code by} : {@link #immuneNow} sans les cartes exemptées. */
    private boolean immuneFrom(CardInstance c, CardInstance by) {
        if (!immuneNow(c)) return false;
        if (!anyDeclares(EffectParts.RestrictionKind.UNAFFECTED_BY_OTHER_CARDS_EXCEPT)) return true;
        boolean was = checkingImmunity;
        checkingImmunity = true;
        try {
            EffectDefinition e = exemption(c);
            return e == null || !e.restriction().affected().test(new Ctx(c, c.controller(), List.of()), by);
        } finally {
            checkingImmunity = was;
        }
    }

    private boolean immuneToAll(CardInstance c) {
        if (checkingImmunity || c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()
                || !anyDeclares(EffectParts.RestrictionKind.UNAFFECTED_BY_ALL_OTHER_CARDS_IF)
                && !anyDeclares(EffectParts.RestrictionKind.UNAFFECTED_BY_OTHER_CARDS_EXCEPT)) return false;
        checkingImmunity = true;
        try {
            if (!ownRuleAllows(c, EffectParts.RestrictionKind.UNAFFECTED_BY_ALL_OTHER_CARDS_IF, c) && exemption(c) == null) {
                immuneSince.remove(c.uid);
                return false;
            }
            if (Integer.valueOf(c.incarnation()).equals(immuneSince.get(c.uid))) return true;
            if (effectsNegated(c)) return false;
            immuneSince.put(c.uid, c.incarnation());
            return true;
        } finally {
            checkingImmunity = false;
        }
    }

    /** Ce monstre face recto n'est pas affecté par les effets des Pièges (Skill Drain compris). */
    private boolean ignoresTraps(CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && (immuneNow(c) || otherSpellTrapShield(c) != null || materialRule(c, EffectParts.RestrictionKind.UNAFFECTED_BY_TRAPS) || hasOwnRule(c, EffectParts.RestrictionKind.UNAFFECTED_BY_TRAPS)
                && !effectsNegatedBesidesSkillDrain(c) && !negatedThisTurnByFilter(c)
                || trapAura(c));
    }

    private boolean checkingTrapAura;

    /** Protection donnée par une autre carte : ses sources ne sont pas elles-mêmes revérifiées (sinon boucle avec Skill Drain). */
    private boolean trapAura(CardInstance c) {
        if (checkingTrapAura) return false;
        checkingTrapAura = true;
        try {
            return restricted(c, EffectParts.RestrictionKind.UNAFFECTED_BY_TRAPS_AURA);
        } finally {
            checkingTrapAura = false;
        }
    }

    /** Une carte face recto (non annulée) contrôlée par l'ADVERSAIRE de {@code player} protège {@code target} avec cette règle (Dust Barrier). */
    private boolean restrictedBySourceOpponent(CardInstance target, int player, EffectParts.RestrictionKind kind) {
        if (!anyDeclares(kind)) return false;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || src.controller() == player || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == kind
                        && e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), target)) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- annulations (Jinzo, Imperial Order, Mystic Probe…)

    /** Annulations temporaires « pendant ce tour » : {catégorie, tour}. */
    private final List<Object[]> turnNegations = new ArrayList<>();

    /** Les effets de cette carte (face recto sur le Terrain) sont-ils annulés ? */
    private boolean effectsNegated(CardInstance c) { return lockedNegated(c) || !foreverShielded(c) && !immuneToAll(c) && (effectsNegatedBesidesSkillDrain(c) || skillDrained(c)) && !negationProof(c); }

    /** Effets annulés pour une raison autre que Skill Drain (Skill Drain seul laisse activer l'effet, annulé à la résolution). */
    private boolean effectsNegatedBesidesSkillDrain(CardInstance c) {
        if (lockedNegated(c)) return true;
        if (foreverShielded(c)) return false;
        if (phaseShielded(c, c)) return true;                           // Fire Formation - Tenken
        Integer victim = negatedVictims.get(c.uid);                     // Dark Ruler Ha Des, Twin-Headed Wolf
        if (victim != null && victim == c.incarnation()) return true;
        if (!c.zone().isOnField() || !c.isFaceUp()) return false;
        if (damageStepNegated.getOrDefault(c.uid, -1) == c.incarnation()) return true;   // Geargiagear Gigant XG
        if (scriptureActive() && c.uid != scriptureUid) return true;                      // Forbidden Scripture
        if (state.phase() == Phase.BATTLE) {                                              // Double Tool C&D
            int[] bp = cardCounters.get(c.uid + ":" + NEGATED_BATTLE_PHASE);
            if (bp != null && bp[0] == c.incarnation() && bp[1] == state.turnNumber()) return true;
        }
        if (pendulumZoneNegated(c)) return true;                                          // Vector Pendulum
        if (c.data.isTrap()) return trapsNegated(c) || negatedThisTurnByFilter(c);
        if (c.data.isSpell()) return spellNegatedThisTurn(c) || negatedThisTurnByFilter(c) || trapRuleActive(EffectParts.RestrictionKind.NEGATE_SPELLS)
                || cardRestrictionActive(EffectParts.RestrictionKind.NEGATE_SPELLS)               // Silent Swordsman LV7
                || cardRestrictionActive(EffectParts.RestrictionKind.NO_SPELLS)
                || negatedByFieldRule(c)                                   // Gate Blocker : Magies de Terrain
                || (c.data.spellType() == SpellType.EQUIP && trapRuleActive(EffectParts.RestrictionKind.NEGATE_EQUIPS));
        if (c.zone() == ZoneType.SPELL_TRAP_ZONE && c.data.isMonster())          // monstre devenu Carte d'Équipement
            return negatedCategoryThisTurn(EffectContext.NegatedCategory.EQUIP_CARDS) || negatedThisTurnByFilter(c) || trapRuleActive(EffectParts.RestrictionKind.NEGATE_EQUIPS);
        return flipEffectsNegated(c);
    }

    /** Skill Drain : monstre face recto sur le Terrain dont les effets sont annulés. */
    private boolean skillDrained(CardInstance c) {
        return c.data.isMonster() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                && (negatedThisTurnByFilter(c) || negatedByACounter(c) || negatedByOpponentMonster(c)
                || negatedByFieldRule(c) || negatedByAura(c)
                || trapRuleActive(EffectParts.RestrictionKind.NEGATE_MONSTER_EFFECTS, c) && !ignoresTraps(c));
    }

    private boolean checkingNegators;

    /** Brain Golem : une carte face recto annule les effets de ce monstre (ses sources ne sont pas revérifiées : pas de boucle). */
    private boolean negatedByAura(CardInstance c) {
        if (checkingNegators) return false;
        checkingNegators = true;
        try {
            return restricted(c, EffectParts.RestrictionKind.NEGATES_EFFECTS);
        } finally {
            checkingNegators = false;
        }
    }

    /** Destiny HERO - Plasma. Une source n'est pas elle-même vérifiée pendant la vérification (deux Plasma : évite la boucle). */
    private boolean negatedByOpponentMonster(CardInstance c) {
        if (checkingNegators || !anyDeclares(EffectParts.RestrictionKind.NEGATES_OPPONENT_MONSTERS)) return false;
        checkingNegators = true;
        try {
            for (CardInstance src : state.allCards())
                if (src.zone() == ZoneType.MONSTER_ZONE && src.isFaceUp() && src.controller() != c.controller()
                        && hasOwnRule(src, EffectParts.RestrictionKind.NEGATES_OPPONENT_MONSTERS) && !effectsNegated(src)) return true;
            return false;
        } finally {
            checkingNegators = false;
        }
    }

    /** Vector Pendulum : sa source n'est pas revérifiée pendant la vérification (deux Vector se font face). */
    private boolean pendulumZoneNegated(CardInstance c) {
        if (checkingNegators || !anyDeclares(EffectParts.RestrictionKind.NEGATE_OPPONENT_PENDULUM_ZONES)
                || !state.player(c.controller()).pendulumScales().contains(c)) return false;
        checkingNegators = true;
        try {
            return state.player(DuelState.opponentOf(c.controller())).pendulumScales().stream().anyMatch(src ->
                    hasOwnRule(src, EffectParts.RestrictionKind.NEGATE_OPPONENT_PENDULUM_ZONES) && !effectsNegated(src));
        } finally {
            checkingNegators = false;
        }
    }

    /** Koa'ki Meiru Powerhand. La source n'est pas revérifiée pendant la vérification (évite la boucle). */
    private boolean negatedByFieldRule(CardInstance c) {
        if (checkingNegators || !anyDeclares(EffectParts.RestrictionKind.NEGATE_FIELD_EFFECTS_OF)) return false;
        checkingNegators = true;
        try {
            for (CardInstance src : state.allCards()) {
                if (src.zone() != ZoneType.MONSTER_ZONE || !src.isFaceUp() || !hasOwnRule(src, EffectParts.RestrictionKind.NEGATE_FIELD_EFFECTS_OF)
                        || effectsNegated(src) || ownShielded(c, src)) continue;
                for (EffectDefinition e : effectsOf(src))
                    if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.NEGATE_FIELD_EFFECTS_OF
                            && e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), c)) return true;
            }
            return false;
        } finally {
            checkingNegators = false;
        }
    }

    /** Alien Mars (exclue par son nom, ce qui évite aussi la récursion). */
    private boolean negatedByACounter(CardInstance c) {
        if (!anyDeclares(EffectParts.RestrictionKind.NEGATE_A_COUNTER_MONSTERS)) return false;
        int[] v = cardCounters.get(c.uid + ":" + EffectContext.A_COUNTER);
        return v != null && v[0] == c.incarnation() && v[1] > 0 && !c.data.name().equals("Alien Mars")
                && cardRestrictionActive(EffectParts.RestrictionKind.NEGATE_A_COUNTER_MONSTERS);
    }

    /** Gorgon's Eye : monstre concerné par une annulation « jusqu'à la fin de ce tour » (restrictThisTurn, filtre sur le monstre). */
    private boolean negatedThisTurnByFilter(CardInstance c) {
        for (Object[] f : floatingRestrictions)
            if ((int) f[0] >= state.turnNumber() && f[1] == EffectParts.RestrictionKind.NEGATE_EFFECTS_THIS_TURN
                    && !(((CardInstance) f[3]).data.isTrap() && (materialRule(c, EffectParts.RestrictionKind.UNAFFECTED_BY_TRAPS) || hasOwnRule(c, EffectParts.RestrictionKind.UNAFFECTED_BY_TRAPS)
                            || (int) f[4] != c.controller() && restricted(c, EffectParts.RestrictionKind.UNAFFECTED_BY_OPPONENT_TRAPS)))
                    && ((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], (int) f[4], List.of()), c)
                    && !lowerLevelShield(c, (CardInstance) f[3]) && !ownShielded(c, (CardInstance) f[3])) return true;
        return false;
    }

    /** Royal Command : les effets des monstres FLIP sont annulés, où qu'ils soient. */
    private boolean flipEffectsNegated(CardInstance c) {
        return c.data.isMonster() && c.data.monster().has(com.ygocraft.engine.card.MonsterAbility.FLIP)
                && (trapRuleActive(EffectParts.RestrictionKind.NEGATE_FLIP_MONSTERS) || monsterNegatesFlips());
    }

    /** Monstre face recto non FLIP qui annule les monstres FLIP (Fiend Skull Dragon) ; un FLIP n'est pas lu : pas de récursion. */
    private boolean monsterNegatesFlips() {
        if (!anyDeclares(EffectParts.RestrictionKind.NEGATE_FLIP_MONSTERS)) return false;
        for (CardInstance src : state.allCards()) {
            if (src.zone() != ZoneType.MONSTER_ZONE || !src.isFaceUp() || src.data.monster().has(com.ygocraft.engine.card.MonsterAbility.FLIP)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.NEGATE_FLIP_MONSTERS && !effectsNegated(src)) return true;
        }
        return false;
    }

    private boolean trapsNegated(CardInstance trap) {
        if (jinzoNegates(trap) || decreeNegates(trap)) return true;      // Jinzo, Royal Decree
        if (negatedThisTurnByFilter(trap)) return true;   // Triangle Ecstasy Spark (NEGATE_EFFECTS_THIS_TURN, filtre sur le Piège)
        return trap.data.trapType() == com.ygocraft.engine.card.TrapType.CONTINUOUS
                && (negatedCategoryThisTurn(EffectContext.NegatedCategory.CONTINUOUS_TRAPS)
                || cardRestrictionActive(EffectParts.RestrictionKind.NEGATE_CONTINUOUS_SPELLS_TRAPS));     // Metal Detector
    }

    private boolean spellNegatedThisTurn(CardInstance spell) {
        return switch (spell.data.spellType()) {
            case CONTINUOUS -> negatedCategoryThisTurn(EffectContext.NegatedCategory.CONTINUOUS_SPELLS)
                    || cardRestrictionActive(EffectParts.RestrictionKind.NEGATE_CONTINUOUS_SPELLS_TRAPS);
            case FIELD -> negatedCategoryThisTurn(EffectContext.NegatedCategory.FIELD_SPELLS);
            case EQUIP -> negatedCategoryThisTurn(EffectContext.NegatedCategory.EQUIP_CARDS);
            default -> false;
        };
    }

    /** Piège face recto avec cette règle (Imperial Order…), et lui-même non annulé (Jinzo, Metal Detector). */
    private boolean trapRuleActive(EffectParts.RestrictionKind kind) { return trapRuleActive(kind, null); }

    /** {@code on} : un Piège auquel ce monstre est insensible (A Wild Monster Appears!) ne compte pas. */
    private boolean trapRuleActive(EffectParts.RestrictionKind kind, CardInstance on) {
        if (!anyDeclares(kind)) return false;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || !src.data.isTrap() || !mayDeclare(src, kind)
                    || on != null && ownShielded(on, src)) continue;
            for (EffectDefinition e : effectsOf(src))       // trapsNegated (coûteux) seulement si la règle correspond
                if (e.restriction() != null && e.restriction().kind() == kind && !trapsNegated(src)) return true;
        }
        return false;
    }

    /** Une carte face recto (non Piège annulé) porte cette restriction globale (ex. Jinzo, monstre). */
    /**
     * Niveau actuel : Niveau imprimé, moins 1 par effet LEVEL_MINUS_ONE et moins 2 par effet LEVEL_MINUS_TWO qui le
     * concernent (minimum 1).
     */
    /** Compteur : « il devient de Niveau N » tant qu'il reste face recto sur le Terrain. */
    public static final String LEVEL_FIXED_KEY = "level_fixed";
    /** « Devient Niveau N » définitif (Marshalling Field, CHANGE_LEVEL_FINAL) : plus aucun bonus ne s'y ajoute. */
    public static final String LEVEL_FINAL_KEY = "level_final";

    /** Pain Painter : « cannot be used as Synchro Material, except for a Zombie Synchro » ce tour (compteur = n° du tour). */
    public static final String ZOMBIE_SYNCHRO_ONLY = "zombie_synchro_only";

    /** Pour les tests : les effets de cette carte sont-ils annulés ? */
    public boolean isNegated(int uid) { return effectsNegated(state.card(uid)); }

    public int effectiveLevel(CardInstance c) {
        if (mirrored(c) != null) return effectiveLevel(mirrored(c));
        if (!c.data.isMonster() || !c.data.monster().hasLevel()) return 0;
        int base = c.data.monster().level();
        if (c.zone() != ZoneType.HAND && c.zone() != ZoneType.MONSTER_ZONE) return base;
        if (c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp()) return base;
        int[] last = cardCounters.get(c.uid + ":" + LEVEL_FINAL_KEY);
        if (last != null && last[0] == c.incarnation() && c.zone() == ZoneType.MONSTER_ZONE) return last[1];
        int[] fixed = cardCounters.get(c.uid + ":" + LEVEL_FIXED_KEY);        // Level Warrior, Emissary from Pandemonium
        if (fixed != null && fixed[0] == c.incarnation()) base = fixed[1];
        int[] set = levelThisTurn.get(c.uid);
        if (set != null && set[0] == state.turnNumber()) base = set[1];
        if (c.zone() == ZoneType.MONSTER_ZONE && restricted(c, EffectParts.RestrictionKind.LEVEL_BECOMES_SEVEN)) base = 7;
        if (c.zone() == ZoneType.MONSTER_ZONE && restricted(c, EffectParts.RestrictionKind.LEVEL_BECOMES_FIVE)) base = 5;
        if (c.zone() == ZoneType.MONSTER_ZONE && (restricted(c, EffectParts.RestrictionKind.LEVEL_BECOMES_FOUR)
                || restricted(c, EffectParts.RestrictionKind.LEVEL_BECOMES_FOUR_IF_FREE))) base = 4;
        if (c.zone() == ZoneType.MONSTER_ZONE && restricted(c, EffectParts.RestrictionKind.LEVEL_BECOMES_ONE)) base = 1;   // Void Imagination
        if (c.zone() == ZoneType.MONSTER_ZONE) base += counter(c, EffectContext.LEVEL_COUNTER);      // Greed Quasar, Level Retuner
        int[] loss = levelLoss.get(c.uid);
        if (loss != null && loss[0] == c.incarnation() && c.zone() == ZoneType.MONSTER_ZONE) base -= loss[1];
        if (c.zone() == ZoneType.MONSTER_ZONE) for (var bonus : equipLevels.entrySet()) {          // Spellbook of Life
            CardInstance eq = state.card(bonus.getKey());
            if (eq != null && eq.incarnation() == bonus.getValue()[0] && eq.isFaceUp() && Integer.valueOf(c.uid).equals(eq.equippedToUid())
                    && !effectsNegated(eq) && !erased(c).contains(eq.uid + ":" + eq.incarnation())) base += bonus.getValue()[1];
        }
        Set<?> old = erased(c);
        if (c.zone() == ZoneType.MONSTER_ZONE && !old.contains(c.uid + ":" + c.incarnation())) base += levelsAdded(c);
        return Math.max(1, base + restrictions(c, EffectParts.RestrictionKind.LEVEL_PLUS_ONE, old, null)
                - restrictions(c, EffectParts.RestrictionKind.LEVEL_MINUS_ONE, old, null)
                - 2 * restrictions(c, EffectParts.RestrictionKind.LEVEL_MINUS_TWO, old, null));
    }

    private Set<?> erased(CardInstance c) {
        Object[] v = levelErased.get(c.uid);
        return v != null && (int) v[0] == c.incarnation() ? (Set<?>) v[1] : Set.of();
    }

    /** « Son Niveau devient N » (CHANGE_LEVEL) : les bonus déjà là sont effacés, ceux qui viendront s'ajoutent. */
    private void eraseLevelBonuses(CardInstance c) {
        Set<Object> old = new java.util.HashSet<>();
        for (var kind : List.of(EffectParts.RestrictionKind.LEVEL_PLUS_ONE, EffectParts.RestrictionKind.LEVEL_MINUS_ONE,
                EffectParts.RestrictionKind.LEVEL_MINUS_TWO)) restrictions(c, kind, Set.of(), old);
        for (Integer uid : equipLevels.keySet()) {
            CardInstance eq = state.card(uid);
            if (eq != null && Integer.valueOf(c.uid).equals(eq.equippedToUid())) old.add(eq.uid + ":" + eq.incarnation());
        }
        if (levelsAdded(c) != 0) old.add(c.uid + ":" + c.incarnation());
        levelErased.put(c.uid, new Object[]{c.incarnation(), old});
        levelLoss.remove(c.uid);
        cardCounters.remove(c.uid + ":" + EffectContext.LEVEL_COUNTER);
    }

    /** {@link EffectParts.RestrictionKind#LEVEL_PLUS_LEVELS_OF} : total des Niveaux des monstres que la carte additionne. */
    private int levelsAdded(CardInstance c) {
        var kind = EffectParts.RestrictionKind.LEVEL_PLUS_LEVELS_OF;
        if (!mayDeclare(c, kind)) return 0;
        for (EffectDefinition e : effectsOf(c)) {
            if (e.restriction() == null || e.restriction().kind() != kind || effectsNegated(c)) continue;
            Ctx ctx = new Ctx(c, c.controller(), List.of());
            return state.player(c.controller()).monsters().stream()
                    .filter(m -> m != c && e.restriction().affected().test(ctx, m)).mapToInt(this::effectiveLevel).sum();
        }
        return 0;
    }

    /** Convulsion of Nature : les Decks sont retournés tant qu'une telle carte est face recto (non annulée). */
    private void syncDecksTurnedOver() {
        boolean on = false;
        var kind = EffectParts.RestrictionKind.DECKS_TURNED_OVER;
        if (anyDeclares(kind)) for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || !mayDeclare(src, kind) || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.DECKS_TURNED_OVER) on = true;
        }
        state.turnDecksOver(on);
    }

    private final int[] secondTossUsed = {-1, -1};                      // Second Coin Toss : n° du tour d'utilisation

    /** Ce joueur contrôle une carte face recto (non annulée) qui lui permet de relancer ses pièces. */
    private boolean maySecondToss(int player) {
        var kind = EffectParts.RestrictionKind.MAY_REDO_COIN_TOSSES;
        if (!anyDeclares(kind)) return false;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || src.controller() != player || !mayDeclare(src, kind) || effectsNegated(src)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.MAY_REDO_COIN_TOSSES) return true;
        }
        return false;
    }

    /**
     * Un monstre face recto (Jinzo) annule ce Piège. Amplifier : le monstre équipé n'annule pas les Pièges de son contrôleur
     * (vérifié sans passer par {@link #restricted}, qui évalue les Pièges annulés : récursion).
     */
    private boolean jinzoNegates(CardInstance trap) {
        var kind = EffectParts.RestrictionKind.NEGATE_TRAPS;
        if (!anyDeclares(kind)) return false;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || src.data.isTrap() || !mayDeclare(src, kind)) continue;
            for (EffectDefinition e : effectsOf(src))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.NEGATE_TRAPS
                        && !(src.controller() == trap.controller() && amplified(src)) && !negatedByOpponentMonster(src) && !negatedThisTurnByFilter(src)) return true;
        }
        return false;
    }

    /** Royal Decree : annule les autres Pièges (sans empêcher de les activer). Deux Décrets ne s'annulent pas entre eux. */
    private boolean decreeNegates(CardInstance trap) {
        if (!anyDeclares(EffectParts.RestrictionKind.NEGATE_OTHER_TRAPS) || hasOwnRule(trap, EffectParts.RestrictionKind.NEGATE_OTHER_TRAPS)) return false;
        for (CardInstance src : state.allCards())
            if (src.zone().isOnField() && src.isFaceUp() && hasOwnRule(src, EffectParts.RestrictionKind.NEGATE_OTHER_TRAPS) && !jinzoNegates(src)) return true;
        return false;
    }

    private boolean amplified(CardInstance monster) {
        var kind = EffectParts.RestrictionKind.DOES_NOT_NEGATE_OWN_TRAPS;
        if (!anyDeclares(kind)) return false;
        for (CardInstance q : state.allCards()) {
            if (!q.zone().isOnField() || !q.isFaceUp() || !mayDeclare(q, kind)) continue;
            for (EffectDefinition e : effectsOf(q))
                if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.DOES_NOT_NEGATE_OWN_TRAPS
                        && e.restriction().affected().test(new Ctx(q, q.controller(), List.of()), monster)) return true;
        }
        return false;
    }

    private boolean cardRestrictionActive(EffectParts.RestrictionKind kind) {
        if (kind == EffectParts.RestrictionKind.NO_DECK_TO_GRAVEYARD           // Earthshattering Event : « ce tour »
                && floatingRestrictions.stream().anyMatch(f -> f[1] == kind && (int) f[0] >= state.turnNumber())) return true;
        if (!anyDeclares(kind)) return false;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp() || src.data.isTrap() || !mayDeclare(src, kind)) continue;
            for (EffectDefinition e : effectsOf(src))
                // Jinzo l'emporte sur Skill Drain (un Piège) : ne pas le vérifier pour NEGATE_TRAPS évite aussi la boucle ;
                // skillDrained (coûteux) seulement pour une carte qui porte la règle
                if (e.restriction() != null && e.restriction().kind() == kind
                        && !negatedByOpponentMonster(src)                                   // Plasma l'emporte aussi sur Jinzo
                        && (kind != EffectParts.RestrictionKind.NO_DECK_TO_GRAVEYARD && kind != EffectParts.RestrictionKind.GRAVEYARD_TO_HAND_BANISHED
                        || !effectsNegated(src) && e.restriction().affected().test(new Ctx(src, src.controller(), List.of()), src))   // « while… »
                        && (kind == EffectParts.RestrictionKind.NEGATE_TRAPS || kind == EffectParts.RestrictionKind.NEGATE_CONTINUOUS_SPELLS_TRAPS
                        || !skillDrained(src))) return true;
        }
        return false;
    }

    private boolean negatedCategoryThisTurn(EffectContext.NegatedCategory cat) {
        for (Object[] n : turnNegations) if (n[0] == cat && (int) n[1] == state.turnNumber()) return true;
        return false;
    }

    private static boolean hasAura(List<EffectDefinition> effects) {
        for (EffectDefinition e : effects) if (e.aura() != null || e.scalingAura() != null) return true;
        return false;
    }

    private int auraBonus(CardInstance target, boolean atk, Set<List<Integer>> except) {
        int sum = 0;
        for (CardInstance src : state.allCards()) {
            if ((!src.zone().isOnField() || !src.isFaceUp())
                    && !(src.zone() == ZoneType.GRAVEYARD && hasOwnRule(src, EffectParts.RestrictionKind.AURA_FROM_GRAVEYARD))
                    || !except.isEmpty() && except.contains(List.of(src.uid, src.incarnation()))) continue;
            List<EffectDefinition> effects = effectsOf(src);
            if (!hasAura(effects) || effectsNegated(src)) continue;             // ex. Magie de Terrain sous Imperial Order
            int part = 0;
            for (EffectDefinition e : effects) {
                Ctx actx = new Ctx(src, src.controller(), List.of());
                if (e.aura() != null && e.aura().affected().test(actx, target))
                    part += atk ? e.aura().atk() : e.aura().def();
                if (e.scalingAura() != null && !e.scalingAura().original() && e.scalingAura().affected().test(actx, target))
                    part += atk ? e.scalingAura().atk().applyAsInt(actx) : e.scalingAura().def().applyAsInt(actx);
                if (e.scalingAura() != null && e.scalingAura().each() != null) part += e.scalingAura().each().applyAsInt(actx, target);
            }
            // protection lue seulement si l'aura touche la cible : elle est coûteuse (Pole Position compare toutes les ATK)
            if (part != 0 && !shieldedFrom(target, src) && !ignoresSpell(src, src.controller(), target) && !ignoresMonster(src, src.controller(), target)) sum += part;
        }
        return sum + sourceBoost(target, atk) - aCounterLoss(target) - (atk ? venomLoss(target) : 0);
    }

    /** Venom Swamp : −500 ATK par Compteur Venin. */
    private int venomLoss(CardInstance c) {
        int[] n = cardCounters.get(c.uid + ":" + EffectContext.VENOM_COUNTER);
        return n != null && n[0] == c.incarnation() && n[1] > 0 && restricted(c, EffectParts.RestrictionKind.VENOM_SAPS) ? 500 * n[1] : 0;
    }

    /** Compteurs A : pendant le calcul des dommages, −300 ATK et DEF par compteur pour un monstre qui combat un « Alien ». */
    private int aCounterLoss(CardInstance c) {
        if (pendingAttack == null || state.damageTiming() != DamageStepTiming.CALCULATION || c.zone() != ZoneType.MONSTER_ZONE) return 0;
        CardInstance foe = pendingAttack[0] == c.uid ? state.card(pendingAttack[1]) : pendingAttack[1] == c.uid ? state.card(pendingAttack[0]) : null;
        if (foe == null || !foe.isFaceUp() || shieldedFrom(c, foe) || !com.ygocraft.engine.effect.Filters.isArchetype(foe, "Alien")) return 0;
        int[] n = cardCounters.get(c.uid + ":" + EffectContext.A_COUNTER);
        return n != null && n[0] == c.incarnation() ? 300 * n[1] : 0;
    }

    /** Vue filtrée avec les stats effectives (auras incluses). */
    public DuelView viewFor(int viewer) {
        DuelView raw = state.viewFor(viewer);
        // Question : « your opponent cannot check cards in the Graveyard while answering »
        boolean answeringQuestion = pendingSelect != null && pendingSelect.player() == viewer
                && "ygocraft.select.question".equals(pendingSelect.promptKey());
        List<CardView> cards = raw.cards().stream().map(v -> {
            if (answeringQuestion && v.zone() == ZoneType.GRAVEYARD)
                return new CardView(v.uid(), CardView.HIDDEN, v.controller(), v.zone(), v.sequence(), v.position(), v.faceUp(), 0, 0);
            // mains révélées (Ceremonial Bell : les deux ; Respect Play : celle du joueur du tour ; The Eye of Truth : l'adverse)
            if (v.hidden() && v.zone() == ZoneType.HAND && restricted(state.card(v.uid()), EffectParts.RestrictionKind.HANDS_REVEALED)) {
                CardInstance h = state.card(v.uid());
                return new CardView(v.uid(), h.data.id(), v.controller(), v.zone(), v.sequence(), v.position(), v.faceUp(), 0, 0);
            }
            CardInstance c = state.card(v.uid());
            if (!v.hidden() && v.zone() == ZoneType.HAND && c.data.isMonster())       // Niveau actuel en main (A Legendary Ocean)
                return new CardView(v.uid(), v.cardId(), v.controller(), v.zone(), v.sequence(), v.position(), v.faceUp(), 0, 0, effectiveLevel(c));
            if (v.hidden() || v.zone() != ZoneType.MONSTER_ZONE) return v;
            return new CardView(v.uid(), v.cardId(), v.controller(), v.zone(), v.sequence(), v.position(),
                    v.faceUp(), effectiveAtk(c), effectiveDef(c), c.rankReduced() ? c.rank() : effectiveLevel(c),       // Rang réduit
                    attributeOf(c), raceOf(c));   // Mirage Token, DNA Surgery
        }).toList();
        return new DuelView(raw.viewer(), raw.turnNumber(), raw.turnPlayer(), raw.phase(), raw.lifePoints(),
                raw.handSizes(), raw.deckSizes(), raw.extraSizes(), cards, raw.chain(), publicMarkers(raw.viewer()), raw.activeSeats(),
                raw.partnerHandSizes());
    }

    /** Compteurs de script montrés aux joueurs : préfixe {@value #SHOWN_COUNTER} (les autres restent internes). */
    public static final String SHOWN_COUNTER = "shown_";

    /**
     * Informations publiques des cartes face recto du Terrain : tours restants (Swords of Revealing Light…),
     * interdiction d'attaquer et destruction différée (effets résolus devant les deux joueurs), compteurs visibles.
     */
    private List<DuelView.Marker> publicMarkers(int viewer) {
        List<DuelView.Marker> out = new ArrayList<>();
        for (int p = 0; p < 2; p++)
            for (CardInstance c : state.player(p).pendulumScales())
                out.add(new DuelView.Marker(c.uid, DuelView.Marker.PENDULUM_SCALE, scaleOf(c)));
        for (CardInstance c : state.allCards()) {                      // Infernoid Decatron, « Umi »… : le nom ACTUEL (public : face recto)
            if (!c.isFaceUp() || !(c.zone().isOnField() || c.zone() == ZoneType.GRAVEYARD)) continue;
            String name = com.ygocraft.engine.effect.Filters.nameOf(c);
            if (!name.equals(c.data.name()))
                out.add(new DuelView.Marker(c.uid, DuelView.Marker.RENAMED + name, (int) state.allCards().stream()
                        .filter(m -> m.data.name().equals(name)).mapToLong(m -> m.data.art()).findFirst().orElse(0)));
        }
        if (viewer == state.turnPlayer() && state.phase().isMain())
            for (int uid : pendulumCandidates(viewer)) out.add(new DuelView.Marker(uid, DuelView.Marker.PENDULUM_SUMMONABLE, 1));
        if (viewer != DuelView.SPECTATOR) {                             // ce que l'écran ne doit pas deviner d'après le texte
            for (CardInstance h : state.player(viewer).hand())          // Blizzard Princess, Girastag : 1 Sacrifice possible
                if (SummonRules.tributesRequired(effectiveLevel(h)) == 2 && state.player(viewer).monsters().stream()
                        .anyMatch(m -> ownRuleAllows(h, EffectParts.RestrictionKind.MAY_TRIBUTE_ONE_IF, m)))
                    out.add(new DuelView.Marker(h.uid, DuelView.Marker.ONE_TRIBUTE, 1));
        }
        for (Object[] f : floatingRestrictions)                          // Ancient Gear Factory : dit seulement au joueur de la main
            if ((f[1] == EffectParts.RestrictionKind.NORMAL_SUMMONED_WITHOUT_TRIBUTES || f[1] == EffectParts.RestrictionKind.ONE_SUMMON_WITHOUT_TRIBUTES) && (int) f[4] == viewer && (int) f[0] >= state.turnNumber())
                for (CardInstance h : state.player(viewer).hand())
                    if (((EffectParts.CardFilter) f[2]).test(new Ctx((CardInstance) f[3], viewer, List.of()), h))
                        out.add(new DuelView.Marker(h.uid, DuelView.Marker.NO_TRIBUTE, 1));
        if (viewer != DuelView.SPECTATOR) for (CardInstance h : state.player(viewer).hand())   // Swift Gaia : idem (un spectateur n’a pas de main)
            // Qliphort : Sacrifier reste un vrai choix (Niveau et ATK d'origine) ; l'écran propose alors de 0 au nombre normal
            if (!hasOwnRule(h, EffectParts.RestrictionKind.LEVEL_BECOMES_FOUR) && ownRuleAllows(h, EffectParts.RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, h)
                    || ownRuleAllows(h, EffectParts.RestrictionKind.MAY_SUMMON_OR_SET_WITHOUT_TRIBUTES_IF, h)
                    || SummonRules.tributesRequired(effectiveLevel(h)) > 0 && graveWaiver(h) != null) out.add(new DuelView.Marker(h.uid, DuelView.Marker.NO_TRIBUTE, 1));
        if (viewer != DuelView.SPECTATOR) {
            int turnNow = state.turnNumber();
            for (CardInstance h : state.player(viewer).hand())
                if (h.data.isMonster() && (restricted(h, EffectParts.RestrictionKind.ONE_FEWER_TRIBUTE)
                        || SummonRules.tributesRequired(effectiveLevel(h)) > 0 && graveDiscount(h) != null
                        || oneFewerTributeTurn[viewer] == turnNow && SummonRules.tributesRequired(effectiveLevel(h)) > 0))
                    out.add(new DuelView.Marker(h.uid, DuelView.Marker.ONE_FEWER_TRIBUTE, 1));
            for (CardInstance h : state.player(viewer).hand()) {
                int fewer = h.data.isMonster() ? restrictions(h, EffectParts.RestrictionKind.ONE_FEWER_TRIBUTE_SUMMON) : 0;
                if (fewer > 0) out.add(new DuelView.Marker(h.uid, DuelView.Marker.ONE_FEWER_TRIBUTE_SUMMON, fewer));
            }
            for (CardInstance h : state.player(viewer).hand()) {
                procedureMarker(out, h, viewer);
                if (h.data.isMonster() && summonBanned(h, viewer, EffectParts.RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_MATCHING))
                    out.add(new DuelView.Marker(h.uid, DuelView.Marker.NO_NORMAL_SUMMON, 1));
            }
            for (CardInstance h : state.player(viewer).hand()) {          // boutons Invoquer / Poser à cacher (Accellight…)
                if (!h.data.isMonster()) continue;
                if (normalSummonForbidden(viewer, h, false, false) != null) out.add(new DuelView.Marker(h.uid, DuelView.Marker.NO_SUMMON_BUTTON, 1));
                if (normalSummonForbidden(viewer, h, true, false) != null) out.add(new DuelView.Marker(h.uid, DuelView.Marker.NO_SET_BUTTON, 1));
            }
            for (CardInstance m : state.player(viewer).monsters())                                          // Gemini : 2e Invocation
                if (m.isFaceUp() && dormant(m) && geminiSummonError(viewer, m, false) != null)
                    out.add(new DuelView.Marker(m.uid, DuelView.Marker.NO_SUMMON_BUTTON, 1));
            for (CardInstance g : state.player(viewer).graveyard())                                        // Endymion, Machina Fortress
                if (hasOwnRule(g, EffectParts.RestrictionKind.PROCEDURE_ALSO_FROM_GRAVEYARD)) procedureMarker(out, g, viewer);
            for (CardInstance x : state.player(viewer).extraDeck()) {      // Fusion « by sending … you control » (Timaeus the Knight of Destiny)
                EffectParts.SummonProcedure proc = summonProcedureOf(x.data);
                if (proc != null && proc.sends()) procedureMarker(out, x, viewer);
            }
            for (CardInstance m : state.player(viewer).monsters())
                if (allowsHandMaterial(m)) out.add(new DuelView.Marker(m.uid, DuelView.Marker.HAND_MATERIAL, 1));
        }
        int turn = state.turnNumber();
        for (CardInstance c : state.allCards()) {
            if (!c.zone().isOnField() || !c.isFaceUp()) continue;
            if (canAttackMonstersInDefense(c)) out.add(new DuelView.Marker(c.uid, DuelView.Marker.ATTACKS_IN_DEFENSE, 1));
            if (!c.overlayUnits().isEmpty()) out.add(new DuelView.Marker(c.uid, DuelView.Marker.MATERIALS, c.overlayUnits().size()));
            int treated = c.isFaceUp() ? counter(c, EffectContext.SYNCHRO_LEVEL_COUNTER + state.turnNumber()) : 0;
            if (treated > 0) out.add(new DuelView.Marker(c.uid, DuelView.Marker.SYNCHRO_LEVEL, treated));
            if (c.geminiUnlocked()) out.add(new DuelView.Marker(c.uid, DuelView.Marker.GEMINI_ACTIVE, 1));
            if (canDeclareDirectAttack(c)) out.add(new DuelView.Marker(c.uid, DuelView.Marker.DIRECT_ATTACK, 1));
            Integer left = lingering.get(c.uid);
            if (left != null) out.add(new DuelView.Marker(c.uid, DuelView.Marker.TURNS_LEFT, left % SCRIPT_HELD));
            int[] ban = attackBans.get(c.uid);
            if (ban != null && ban[0] == c.incarnation() && turn <= ban[1])
                out.add(new DuelView.Marker(c.uid, DuelView.Marker.NO_ATTACK_UNTIL, ban[1]));
            for (Object[] d : delayedDestroy)
                if (d[0] == c && (int) d[1] == c.incarnation()) out.add(new DuelView.Marker(c.uid, DuelView.Marker.DESTROYED_ON, (int) d[2]));
            String prefix = c.uid + ":" + SHOWN_COUNTER;
            for (Map.Entry<String, int[]> e : cardCounters.entrySet())
                if (e.getKey().startsWith(prefix) && e.getValue()[0] == c.incarnation() && e.getValue()[1] != 0)
                    out.add(new DuelView.Marker(c.uid, e.getKey().substring(prefix.length() - SHOWN_COUNTER.length()), e.getValue()[1]));
        }
        for (int p = 0; p < 2; p++)
            if (borrowedTribute(p) != null) out.add(new DuelView.Marker(borrowedTribute(p).uid, DuelView.Marker.BORROWED_TRIBUTE, 1));
        for (int p = 0; p < 2; p++)
            for (CardInstance m : state.player(DuelState.opponentOf(p)).monsters())
                if (stormTributable(p, m)) out.add(new DuelView.Marker(m.uid, DuelView.Marker.STORM_TRIBUTE, 1));
        for (int uid : lentMaterials.keySet()) {
            CardInstance c = state.card(uid);
            if (c != null && c.zone() == ZoneType.MONSTER_ZONE && lentTo(c, 1 - c.controller()))
                out.add(new DuelView.Marker(uid, DuelView.Marker.BORROWED_MATERIAL, 1));
        }
        for (Object[] b : zoneBlocks)
            if (blockActive(b)) out.add(new DuelView.Marker(((CardInstance) b[0]).uid, DuelView.BLOCKED_ZONES, (int) b[2]));
        for (Object[] b : conditionalBlocks)
            if (holds(b)) out.add(new DuelView.Marker(((CardInstance) b[0]).uid, DuelView.BLOCKED_ZONES, (int) b[1]));
        for (Object[] h : phaseHooks) {                                  // Final Countdown : seulement une carte visible de tous
            if (!"turn_end".equals(h[1]) || !(h[2] instanceof CardInstance c)) continue;
            if (c.zone() == ZoneType.GRAVEYARD || c.isFaceUp() && (c.zone() == ZoneType.BANISHED || c.zone().isOnField()))
                out.add(new DuelView.Marker(c.uid, DuelView.Marker.WIN_AT_END_OF, (int) h[0]));
        }
        out.sort(java.util.Comparator.comparingInt(DuelView.Marker::uid).thenComparing(DuelView.Marker::key));
        return out;
    }

    // =====================================================================================
    // Contexte d'effet (seule API exposée aux scripts)
    // =====================================================================================

    private final class Ctx implements EffectContext {
        // Coppelia : toute sortie d'une Zone Monstre hors chaîne (coût, effet continu ou différé) est attribuée au joueur de ce contexte.
        private void moveCard(CardInstance c, ZoneType to, int sequence) { moveCard(c, to, sequence, c.controller()); }

        private void moveCard(CardInstance c, ZoneType to, int sequence, int owner) {
            boolean offChain = resolving == null && c.zone() == ZoneType.MONSTER_ZONE && to != ZoneType.MONSTER_ZONE && to != ZoneType.OVERLAY
                    && c.controller() != controller;
            ZoneType from = c.zone();
            DuelEngine.this.moveCard(c, to, sequence, owner);
            if (to == ZoneType.GRAVEYARD && c.zone() == ZoneType.GRAVEYARD && from != ZoneType.GRAVEYARD && !paying && !ruleMaterials)
                events.add(new DuelEvent.GraveByCardEffect(c.uid, from));
            if (offChain) removedBy.put(c.uid, new int[]{c.incarnation(), controller});
        }

        private final CardInstance source;
        private final int controller;
        private final List<CardInstance> targets;
        private final Map<Integer, ZoneType> targetZones = new HashMap<>();
        private final List<List<Integer>> answers;
        private int answerIndex;
        private int eventsAtStart = events.size();
        private boolean silentMutation;                        // modifications sans événement (stats, équipement)

        Ctx(CardInstance source, int controller, List<CardInstance> targets) { this(source, controller, targets, List.of()); }

        Ctx(CardInstance source, int controller, List<CardInstance> targets, List<List<Integer>> answers) {
            this.source = source;
            this.controller = controller;
            this.targets = targets;
            this.answers = answers;
            for (CardInstance t : targets) if (t != null) targetZones.put(t.uid, t.zone());
        }

        @Override public List<CardInstance> select(int player, String promptKey, List<CardInstance> candidates, int min, int max) {
            return doSelect(player, promptKey, candidates, min, max, false);
        }

        @Override public List<CardInstance> selectRevealed(String promptKey, List<CardInstance> candidates, int min, int max) {
            return doSelect(controller, promptKey, candidates, min, max, true);
        }

        @Override public List<CardInstance> selectRevealed(int player, String promptKey, List<CardInstance> candidates, int min, int max) {
            return doSelect(player, promptKey, candidates, min, max, true);
        }

        private List<CardInstance> doSelect(int player, String promptKey, List<CardInstance> candidates, int min, int max, boolean revealed) {
            if (candidates.isEmpty() || max <= 0) return List.of();      // rien à choisir : aucune réponse consommée, même au rejeu
            if (answerIndex < answers.size()) {                    // rejeu : réponse déjà donnée
                return answers.get(answerIndex++).stream().map(state::card).toList();
            }
            boolean late = lateQuestion("select");
            List<CardInstance> unique = candidates.stream().distinct().toList();   // un Piège-Monstre compte parmi les monstres ET les Pièges
            int lo = Math.min(min, unique.size()), hi = Math.min(max, unique.size());
            List<Integer> uids = unique.stream().map(c -> c.uid).toList();
            List<Long> shown = unique.stream().map(c -> revealed || visibleTo(player, c) ? c.data.id() : 0L).toList();
            PendingDecision.SelectCards request = new PendingDecision.SelectCards(player, promptKey, uids, shown, lo, hi);
            if (late) return linkRun.ask(request).stream().map(state::card).toList();
            throw new NeedSelection(request);
        }

        /** Vrai : le duel a déjà changé, la question suspend le maillon ; faux : rejeu ; hors maillon, c'est une erreur. */
        private boolean lateQuestion(String what) {
            boolean dirty = events.size() > eventsAtStart || silentMutation;
            if (onLinkThread()) return linkRun.paused || dirty || !(answers instanceof ArrayList);
            if (dirty) throw new IllegalStateException("script " + source.data.id() + ": " + what + "() after modifying the duel");
            return false;
        }

        /** Peut-on encore poser une question facultative (« you can … instead ») ? */
        /**
         * Lightsworn Sanctuary : des « Lightsworn » face recto détruits par un effet ; leur contrôleur retire 2 Compteurs Éclat
         * de son Terrain pour chacun, en une seule décision (tous ou aucun). Renvoie les cartes sauvées.
         * Toutes les questions sont posées avant de retirer le moindre Compteur (rejeu).
         */
        private List<CardInstance> savedByShine(List<CardInstance> doomed) {
            String key = SHOWN_COUNTER + "shine";
            if (!anyDeclares(EffectParts.RestrictionKind.SHINE_COUNTERS_SAVE_LIGHTSWORN)) return List.of();
            List<CardInstance> saved = new ArrayList<>();
            Map<CardInstance, Integer> taken = new java.util.LinkedHashMap<>();
            for (int p = 0; p < 2; p++) {
                int player = p;
                List<CardInstance> group = doomed.stream().filter(c -> c.controller() == player && c.zone().isOnField() && c.isFaceUp()
                        && com.ygocraft.engine.effect.Filters.isArchetype(c, "Lightsworn") && !shielded(c)
                        && !restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT)).toList();
                if (group.isEmpty()) continue;
                List<CardInstance> mine = state.allCards().stream().filter(x -> x.zone().isOnField() && x.isFaceUp() && x.controller() == player).toList();
                List<CardInstance> holders = new ArrayList<>(mine.stream().filter(x -> cardCounter(x, key) > 0).toList());
                int need = 2 * group.size(), total = holders.stream().mapToInt(x -> cardCounter(x, key)).sum();
                if (total < need || mine.stream().noneMatch(x -> hasOwnRule(x, EffectParts.RestrictionKind.SHINE_COUNTERS_SAVE_LIGHTSWORN)
                        && !effectsNegated(x))) continue;
                if (mayAsk() && chooseOption(player, "ygocraft.select.shine_save", List.of("ygocraft.option.yes", "ygocraft.option.no")) == 1) continue;
                for (int left = need; left > 0; left--) {
                    List<CardInstance> from = holders.stream().filter(x -> cardCounter(x, key) > taken.getOrDefault(x, 0)).toList();
                    CardInstance x = from.size() == 1 || total == need || !mayAsk() ? from.getFirst()
                            : select(player, "ygocraft.select.shine_counter_from", from, 1, 1).getFirst();
                    taken.merge(x, 1, Integer::sum);
                }
                saved.addAll(group);
            }
            taken.forEach((x, n) -> setCardCounter(x, key, cardCounter(x, key) - n));
            return saved;
        }

        private boolean mayAsk() {
            return onLinkThread() || answers instanceof ArrayList && events.size() == eventsAtStart && !silentMutation;
        }


        @Override public int chooseOption(int player, String promptKey, List<String> optionKeys) {
            if (optionKeys.size() <= 1) return 0;                                             // avant le rejeu : rien n'a été enregistré
            if (answerIndex < answers.size()) return answers.get(answerIndex++).getFirst();   // rejeu
            boolean late = lateQuestion("chooseOption");
            PendingDecision.SelectCards request = PendingDecision.SelectCards.option(player, promptKey, optionKeys);
            if (late) return linkRun.ask(request).getFirst();
            throw new NeedSelection(request);
        }
        @Override public DuelState state() { return state; }
        @Override public CardInstance source() { return source; }
        @Override public int controller() { return controller; }
        @Override public List<CardInstance> targets() { return targets; }
        @Override public List<DuelEvent> recentEvents() { return recentEvents; }
        @Override public int effectiveAtk(CardInstance c) { return DuelEngine.this.effectiveAtk(c); }
        @Override public int effectiveDef(CardInstance c) { return DuelEngine.this.effectiveDef(c); }
        @Override public int[] statsDuringCalculation(CardInstance c) {
            DamageStepTiming now = state.damageTiming();
            state.setDamageTiming(DamageStepTiming.CALCULATION);
            try { return new int[]{DuelEngine.this.effectiveAtk(c), DuelEngine.this.effectiveDef(c)}; }
            finally { state.setDamageTiming(now); }
        }

        /** Incarnation de chaque cible au moment de l'activation (uid → incarnation). */
        private final Map<Integer, Integer> expectedIncarnation = new HashMap<>();

        Ctx expect(List<Integer> uids, List<Integer> incarnations) {
            for (int i = 0; i < Math.min(uids.size(), incarnations.size()); i++) expectedIncarnation.put(uids.get(i), incarnations.get(i));
            return this;
        }

        /**
         * Une cible est encore valide si c'est toujours « la même carte » qu'à l'activation : même incarnation (elle n'a
         * pas quitté sa zone puis été remise, ni été remise face verso). Une carte retournée dans le deck n'existe plus.
         */
        @Override public boolean isStillValidTarget(CardInstance t) {
            if (t == null || state.card(t.uid) != t) return false;
            Integer expected = expectedIncarnation.get(t.uid);
            if (expected != null) return expected == t.incarnation();
            return targetZones.get(t.uid) == t.zone();
        }

        /**
         * La cible ignore cet effet (ex. Deepsea Warrior : « unaffected by Spell effects » tant qu'Umi est sur le Terrain ;
         * Lunatite : Magies de l'adversaire seulement, d'après le joueur qui active ou applique l'effet).
         */
        @Override public void negateAndShield(CardInstance c) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            negateEffects(c);
            lockedNegations.put(c.uid, c.incarnation());
            shieldFromOtherCards(c);
        }

        @Override public boolean destroyIgnoringShield(CardInstance c) {
            Integer had = foreverShields.remove(c.uid);
            boolean done = destroy(c);
            if (!done && had != null) foreverShields.put(c.uid, had);
            return done;
        }

        @Override public void shieldFromOtherCards(CardInstance c) {
            silentMutation = true;
            if (c.zone() == ZoneType.MONSTER_ZONE) foreverShields.put(c.uid, c.incarnation());
        }

        @Override public void unaffectedByYourOtherCards(CardInstance c) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return;
            silentMutation = true;
            ownShields.put(c.uid, new int[]{c.incarnation(), controller, source.uid});
        }

        @Override public void unaffectedByPlayerThisTurn(CardInstance c, int player) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            ownShields.put(c.uid, new int[]{c.incarnation(), player, -1, state.turnNumber()});
        }

        @Override public void unaffectedByOtherSpellTrapsThisTurn(CardInstance c) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            spellTrapShields.put(c.uid, new Object[]{c.incarnation(), state.turnNumber(), source});
        }

        @Override public void negateAndShieldThisPhase(CardInstance c) {
            silentMutation = true;
            if (c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp())
                phaseShields.put(c.uid, new Object[]{c.incarnation(), state.turnNumber(), state.phase(), source});
        }

        @Override public void negateAndShieldThisTurn(CardInstance c) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            int uid = c.uid, body = c.incarnation();
            restrictThisTurn(EffectParts.RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, m) -> m.uid == uid && m.incarnation() == body);
            phaseShields.put(uid, new Object[]{body, state.turnNumber(), null, source});
        }

        @Override public void addTurnShield(CardInstance c) {
            if (!c.zone().isOnField() || shielded(c)) return;
            silentMutation = true;
            int[] t = turnShields.get(c.uid);
            int n = t == null || t[0] != c.incarnation() || t[1] != state.turnNumber() ? 0 : t[2];
            turnShields.put(c.uid, new int[]{c.incarnation(), state.turnNumber(), n + 1});
        }

        @Override public boolean unaffectedByThisEffect(CardInstance c) { return shielded(c); }

        private boolean shielded(CardInstance target) {
            // shortcut: les restrictions continues de monstres adverses (pas leurs auras d'ATK/DEF) touchent encore ce monstre ; à revoir si une carte du pool le montre.
            return !paying && !negatingSummon && source != null && target.zone() == ZoneType.MONSTER_ZONE && (shieldedFrom(target, source)
                    || ignoresSpell(source, controller, target) || ignoresMonster(source, controller, target) || ignoresHoleTrap(source, target)
                    || lowerLevelActivation(target)
                    || targetImmune().contains(lifeKey(target)));
        }

        /** Le monstre (pas une Échelle) dont l'effet activé se résout, sinon null. */
        private CardInstance activatingMonster() {
            return resolving != null && resolving.source().data.isMonster() && !inPendulumZone(resolving.source()) ? resolving.source() : null;
        }

        private boolean lowerLevelActivation(CardInstance target) {
            CardInstance by = activatingMonster() != null ? activatingMonster() : deferredActivator;
            return by == source && lowerLevelShield(target, source);
        }

        /** Monstres insensibles au ciblage visés par l'effet de monstre en cours, ou par celui qui a posé l'effet différé qui agit. */
        private Set<Long> targetImmune() {
            if (resolving == null || !resolving.source().data.isMonster()) return deferredImmune;
            Set<Long> out = new HashSet<>(deferredImmune);
            for (int uid : resolving.targetUids()) {
                CardInstance t = state.card(uid);
                if (t != null && restricted(t, EffectParts.RestrictionKind.UNAFFECTED_BY_TARGETING_MONSTER_EFFECTS)) out.add(lifeKey(t));
            }
            return out;
        }

        private EffectParts.Resolution deferred(EffectParts.Resolution r) {
            Set<Long> immune = targetImmune();
            CardInstance activator = activatingMonster();
            if (immune.isEmpty() && activator == null) return r;
            return ctx -> {
                Set<Long> outer = deferredImmune;
                CardInstance outerActivator = deferredActivator;
                deferredImmune = immune;
                deferredActivator = activator;
                try { r.resolve(ctx); } finally { deferredImmune = outer; deferredActivator = outerActivator; }
            };
        }

        @Override public boolean destroy(CardInstance c) { return destroyTo(c, ZoneType.GRAVEYARD); }

        @Override public void destroyAll(List<CardInstance> cards) { destroyTogether(cards, this::destroy); }

        @Override public void destroyAndBanishAll(List<CardInstance> cards) { destroyTogether(cards, this::destroyAndBanish); }

        private void destroyTogether(List<CardInstance> cards, java.util.function.Consumer<CardInstance> one) {
            Set<CardInstance> outer = destroyGroup;
            destroyGroup = Set.copyOf(cards);
            // destruction simultanée : les protections sont lues avant la 1re destruction (The Lady in Wight part avec les autres)
            List<CardInstance> exposed = new ArrayList<>(cards.stream().filter(c -> !(c.zone().isOnField() && shielded(c))).toList());
            exposed.removeAll(savedBySpellCounters(exposed.stream()
                    .filter(c -> !restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT)).toList()));
            exposed.removeIf(c -> restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT));   // Energy Bravery part aussi
            exposed.removeAll(savedByShine(exposed));                                                          // Lightsworn Sanctuary
            savedByGraveGuard(exposed);
            savedByDeckBanish(exposed);
            if (cards.size() > 1) savedByGraveRitual(exposed);                                                 // Hymn of Light
            try {
                if (exposed.size() > 1) sendToSave(exposed);
                if (exposed.size() > 1) destroyOtherToSave(exposed);
                if (exposed.size() > 1) scaleToSave(exposed);
                if (exposed.size() > 1) detachToSave(exposed);
                if (exposed.size() > 1) exposed.forEach(c -> askPlaceAsSpell(c, true));
                exposed.forEach(one);
            } finally { destroyGroup = outer; askedInGroup.clear(); declinedScales.clear(); declinedOther.clear(); }
        }

        private final Set<Integer> askedInGroup = new HashSet<>();

        private boolean savedByFirstShield(CardInstance c) {
            if (c.controller() == controller || c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()
                    || !anyDeclares(EffectParts.RestrictionKind.FIRST_OPPONENT_EFFECT_DESTRUCTION_SAVED)) return false;
            for (CardInstance src : state.player(c.controller()).pendulumScales()) {
                if (effectsNegated(src) || !hasOwnRule(src, EffectParts.RestrictionKind.FIRST_OPPONENT_EFFECT_DESTRUCTION_SAVED)
                        || !ownRuleAllows(src, EffectParts.RestrictionKind.FIRST_OPPONENT_EFFECT_DESTRUCTION_SAVED, c)) continue;
                String key = src.uid + ":" + c.uid + ":" + c.incarnation();          // EDOPro : compteur porté par le monstre
                if (!Integer.valueOf(state.turnNumber()).equals(firstShieldUsed.put(key, state.turnNumber()))) return true;
            }
            return false;
        }

        /** Toon Kingdom : tous les Toons détruits d'un joueur sont sauvés en bannissant autant de cartes du dessus de son Deck. */
        private void savedByDeckBanish(List<CardInstance> doomed) {
            for (int p = 0; p < 2; p++) {
                int player = p;
                List<CardInstance> saved = doomed.stream().filter(c -> c.controller() == player && deckBanishGuard(c) != null).toList();
                if (saved.isEmpty() || state.player(p).deck().size() < saved.size()) continue;
                CardInstance guard = deckBanishGuard(saved.getFirst());
                if (mayAsk() && select(p, "ygocraft.select.banish_deck_instead", List.of(guard), 0, 1).isEmpty()) continue;
                for (int i = 0; i < saved.size(); i++) banishDeckTop(guard, p);
                doomed.removeAll(saved);
            }
        }

        /** « banish this card from your GY instead » : retire de {@code doomed} les cartes sauvées (Performapal Thunderhino). */
        private void savedByGraveGuard(List<CardInstance> doomed) {
            guardAgainst = controller;
            for (int p = 0; p < 2; p++) {
                int player = p;
                List<CardInstance> saved = doomed.stream().filter(c -> c.controller() == player && !graveGuards(c).isEmpty()).toList();
                if (saved.isEmpty()) continue;
                List<CardInstance> guards = graveGuards(saved.getFirst());
                CardInstance guard = !mayAsk() ? guards.getFirst()
                        : select(p, "ygocraft.select.destroy_instead", guards, 0, 1).stream().findFirst().orElse(null);
                if (guard == null) continue;
                List<CardInstance> covered = saved.stream().filter(c -> guardsFromGrave(guard, c)).toList();
                DuelEngine.this.moveCard(guard, ZoneType.BANISHED, -1);
                doomed.removeAll(covered);
            }
            guardAgainst = -1;
        }

        /** Destruction simultanée : une seule carte bannie sauve tous les Monstres Rituels de son joueur. */
        private void savedByGraveRitual(List<CardInstance> doomed) {
            for (int p = 0; p < 2; p++) {
                int player = p;
                List<CardInstance> rituals = doomed.stream().filter(m -> m.controller() == player && !ritualGraveSavers(m).isEmpty()).toList();
                if (rituals.isEmpty()) continue;
                List<CardInstance> savers = ritualGraveSavers(rituals.getFirst());
                CardInstance saver = !mayAsk() ? savers.getFirst()
                        : select(p, "ygocraft.select.destroy_instead", savers, 0, 1).stream().findFirst().orElse(null);
                if (saver == null) continue;
                DuelEngine.this.moveCard(saver, ZoneType.BANISHED, -1);
                doomed.removeAll(rituals);
            }
        }

        private void askPlaceAsSpell(CardInstance c, boolean group) {
            if (askedInGroup.contains(c.uid) || !mayBePlacedAsSpell(c) || !mayAsk()) return;
            boolean yes = !select(c.controller(), "ygocraft.select.place_as_spell", List.of(c), 0, 1).isEmpty();
            if (yes) spellDeclined.remove(c.uid); else spellDeclined.add(c.uid);
            if (group) askedInGroup.add(c.uid);
        }

        /** Yosenju Shinchu L, destruction simultanée : la carte Pendule détruite sauve tous les monstres concernés. */
        private void scaleToSave(List<CardInstance> exposed) {
            for (int p = 0; p < 2; p++)
                for (CardInstance guard : List.copyOf(state.player(p).pendulumScales())) {
                    if (exposed.contains(guard) || destroyGroup.contains(guard)) continue;
                    guardDestroyer = controller;
                    boolean fieldWide = hasOwnRule(guard, EffectParts.RestrictionKind.SCALE_SAVES_FIELD_FROM_OPPONENT);
                    List<CardInstance> saved = exposed.stream().filter(m -> (m.zone() == ZoneType.MONSTER_ZONE || fieldWide && m.zone().isOnField())
                            && m != guard && m.controller() == guard.controller() && optionalGuard(guard, m)).toList();
                    guardDestroyer = -1;
                    if (saved.isEmpty()) continue;
                    if (mayAsk() && select(p, "ygocraft.select.destroy_instead", List.of(guard), 0, 1).isEmpty()) {
                        declinedScales.add(guard.uid);
                        continue;
                    }
                    events.add(new DuelEvent.CardDestroyed(guard.uid, false));
                    DuelEngine.this.graveByEffect(guard);
                    exposed.removeAll(saved);
                }
        }

        /** Lead Yoke, destruction simultanée : on choisit AVANT toute destruction lequel des monstres un Matériel sauve. */
        /** Yang Zing Prana : une carte envoyée au Cimetière sauve tous les monstres concernés de la destruction simultanée. */
        private void sendToSave(List<CardInstance> exposed) {
            for (int p = 0; p < 2; p++)
                for (CardInstance guard : List.copyOf(state.player(p).spellTraps())) {
                    if (!guard.isFaceUp() || doomed.contains(guard.uid) || exposed.contains(guard)
                            || !hasOwnRule(guard, EffectParts.RestrictionKind.SENT_INSTEAD_OF_DESTRUCTION_GROUP) || effectsNegated(guard)) continue;
                    int owner = p;
                    List<CardInstance> saved = exposed.stream().filter(m -> m.controller() == owner && effectsOf(guard).stream()
                            .anyMatch(e -> e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.SENT_INSTEAD_OF_DESTRUCTION_GROUP
                                    && e.restriction().affected().test(new Ctx(guard, guard.controller(), List.of()), m))).toList();
                    if (saved.isEmpty() || mayAsk() && select(p, "ygocraft.select.send_instead_group", List.of(guard), 0, 1).isEmpty()) continue;
                    DuelEngine.this.moveCard(guard, ZoneType.GRAVEYARD, -1);
                    exposed.removeAll(saved);
                }
        }

        /** Kozmo Landwalker, destruction simultanée : 1 autre carte détruite sauve toutes les cartes concernées. */
        private void destroyOtherToSave(List<CardInstance> exposed) {
            var kind = EffectParts.RestrictionKind.GUARDS_BY_DESTROYING_OTHER;
            for (int p = 0; p < 2; p++) {
                if (p == controller) continue;
                for (CardInstance guard : List.copyOf(state.player(p).monsters())) {
                    if (!guard.isFaceUp() || doomed.contains(guard.uid) || !hasOwnRule(guard, kind) || effectsNegated(guard)) continue;
                    int owner = p;
                    List<CardInstance> saved = exposed.stream().filter(m -> m.controller() == owner && m.isFaceUp() && ownRuleAllows(guard, kind, m)).toList();
                    if (saved.isEmpty()) continue;
                    List<CardInstance> others = state.allCards().stream().filter(c -> c.controller() == owner && c.zone().isOnField() && c.isFaceUp()
                            && !exposed.contains(c) && !destroyGroup.contains(c) && ownRuleAllows(guard, kind, c)
                            && !restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT)).toList();
                    if (others.isEmpty()) continue;
                    CardInstance chosen = mayAsk() ? select(owner, "ygocraft.select.destroy_instead", others, 0, 1).stream().findFirst().orElse(null) : others.getFirst();
                    if (chosen == null) { declinedOther.add(guard.uid); continue; }
                    events.add(new DuelEvent.CardDestroyed(chosen.uid, false));
                    DuelEngine.this.graveByEffect(chosen);
                    exposed.removeAll(saved);
                }
            }
        }

        private void detachToSave(List<CardInstance> doomed) {
            for (int p = 0; p < 2; p++)
                for (CardInstance guard : List.copyOf(state.player(p).monsters())) {
                    if (guard.overlayUnits().isEmpty()) continue;
                    List<CardInstance> saved = doomed.stream().filter(m -> detachGuards(guard, m)
                            && !restricted(m, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT)).toList();
                    if (saved.isEmpty()) continue;
                    boolean ask = mayAsk();                // hors maillon (règle, coût) : le 1er monstre est sauvé d'office
                    CardInstance m = !ask ? saved.getFirst()
                            : select(p, "ygocraft.select.detach_save", saved, 0, 1).stream().findFirst().orElse(null);
                    if (m == null) continue;
                    List<CardInstance> units = guard.overlayUnits();
                    CardInstance unit = !ask || units.size() == 1 ? units.getFirst()
                            : select(p, "ygocraft.select.detach_effect", units, 1, 1).getFirst();
                    DuelEngine.this.moveCard(unit, ZoneType.GRAVEYARD, -1);
                    doomed.remove(m);
                }
        }

        @Override public boolean destroyAndBanish(CardInstance c) {
            return destroyTo(c, restricted(c, EffectParts.RestrictionKind.CANNOT_BE_BANISHED) || banishForbidden(controller) ? ZoneType.GRAVEYARD : ZoneType.BANISHED);
        }

        @Override public boolean destroyToDeckTop(CardInstance c) { return destroyTo(c, ZoneType.DECK); }

        private boolean destroyTo(CardInstance c, ZoneType destination) {
            if (!c.zone().isOnField() || shielded(c) || doomed.contains(c.uid)) return false;
            if (destination == ZoneType.GRAVEYARD && marked(banishOnDestroy, c) && !noBanishing()) destination = ZoneType.BANISHED;
            if (source != null && source.uid == c.uid && restricted(c, EffectParts.RestrictionKind.NOT_DESTROYED_BY_OWN_EFFECT)) return false;   // Earthbound Linewalker
            if (restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT) || counter(c, EffectContext.EFFECT_PROOF_COUNTER) > 0) return false;
            if (hasOwnRule(c, EffectParts.RestrictionKind.SHINE_COUNTERS_INSTEAD) && !effectsNegated(c) && cardCounter(c, SHOWN_COUNTER + "shine") >= 2) {
                setCardCounter(c, SHOWN_COUNTER + "shine", cardCounter(c, SHOWN_COUNTER + "shine") - 2);                                                  // Realm of Light
                return false;
            }
            if (!destroyGroup.contains(c) && !savedByShine(List.of(c)).isEmpty()) return false;              // Sanctuary (groupe : destroyAll)
            if (c.controller() != controller && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT)) return false;   // Pandemonium Watchbear
            if (restrictedBySourceOpponent(c, controller, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_SOURCE_OPPONENT_EFFECT)) return false;   // Gravekeeper's Shaman
            if (targets.contains(c) && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_TARGETING_EFFECT)) return false;
            if (resolving != null && resolving.source() != null && (resolving.source().data.isSpell() || resolving.source().data.isTrap())
                    && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_SPELL_TRAP)) return false;   // Exodia Necross
            if (resolving != null && resolving.source() != null && resolving.source().data.isSpell()
                    && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_SPELLS)) return false;      // Infernal Sniper
            if (resolving != null && resolving.source() != null && resolving.source().data.isTrap()
                    && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_TRAPS)) return false;       // Jade Knight
            if (resolving != null && resolving.source() != null && resolving.source().data.isMonster()
                    && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_MONSTERS)) return false;    // Ritual Cage
            if (resolving != null && resolving.source() != null && resolving.source().data.isMonster() && resolving.controller() != c.controller()
                    && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_MONSTERS)) return false;    // Soltite
            if (!targets.contains(c) && resolving != null && resolving.source() != null
                    && (resolving.source().data.isSpell() || resolving.source().data.isTrap())
                    && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_UNTARGETED_SPELL_TRAP)) return false;
            if (!targets.contains(c) && restricted(c, EffectParts.RestrictionKind.ONCE_PER_TURN_UNTARGETED_INDESTRUCTIBLE)) {
                int[] u = effectShieldUsed.get(c.uid);
                if (u == null || u[0] != c.incarnation() || u[1] != state.turnNumber()) {
                    effectShieldUsed.put(c.uid, new int[]{c.incarnation(), state.turnNumber()});
                    return false;
                }
            }
            if (resolving != null && resolving.source() != null && (resolving.source().data.isSpell() || resolving.source().data.isTrap())
                    && restricted(c, EffectParts.RestrictionKind.ONCE_PER_TURN_SPELL_TRAP_INDESTRUCTIBLE)) {   // Blackwing - Kris
                int[] u = effectShieldUsed.get(c.uid);
                if (u == null || u[0] != c.incarnation() || u[1] != state.turnNumber()) {
                    effectShieldUsed.put(c.uid, new int[]{c.incarnation(), state.turnNumber()});
                    return false;
                }
            }
            if (savedByFirstShield(c)) return false;                               // Timebreaker Magician
            if (spendsOncePerTurnShield(c) || spendsTwiceShield(c)) return false;   // Clock Resonator, Gagagashield
            if (spendsGuardCounter(c)) return false;                     // Card Guard
            if (equipShield(c, true)) return false;                      // Noble Arms of Destiny
            if (cardCounter(c, DESTRUCTION_SHIELD) > 0) {                // Magic Reflector : le compteur est retiré à la place
                setCardCounter(c, DESTRUCTION_SHIELD, cardCounter(c, DESTRUCTION_SHIELD) - 1);
                return false;
            }
            if (c.controller() != controller && c.isFaceUp() && !effectsNegated(c)                 // Clear Vice Dragon
                    && hasOwnRule(c, EffectParts.RestrictionKind.DISCARD_INSTEAD_OF_OPPONENT_EFFECT) && !state.player(c.controller()).hand().isEmpty()) {
                List<CardInstance> hand = state.player(c.controller()).hand();
                CardInstance paid = mayAsk()
                        ? select(c.controller(), "ygocraft.select.discard_instead", hand, 0, 1).stream().findFirst().orElse(null) : hand.getFirst();
                if (paid != null) { new Ctx(c, c.controller(), List.of()).paying().discard(paid); return false; }
            }
            if (restricted(c, EffectParts.RestrictionKind.DISCARD_COPY_TO_SURVIVE)) {   // shortcut: défausse sans demander s'il y a une copie
                CardInstance copy = state.player(c.controller()).hand().stream().filter(h -> h.data.name().equals(c.data.name())).findFirst().orElse(null);
                if (copy != null) { paying().discard(copy); return false; }
            }
            if (spendsCounterInstead(c, EffectParts.RestrictionKind.COUNTER_INSTEAD_OF_EFFECT_DESTRUCTION)) return false;   // Metal Shooter
            Integer shielded = resolving == null ? null : trapShields.get(resolving.number());
            if (shielded != null && c.data.isTrap() && c.controller() == shielded) return false;   // Fake Trap
            if (!destroyGroup.contains(c) && !savedBySpellCounters(List.of(c)).isEmpty()) return false;   // destructions groupées : vues par destroyAll
            if (!destroyGroup.contains(c)) {
                List<CardInstance> one = new ArrayList<>(List.of(c));
                savedByGraveGuard(one);
                savedByDeckBanish(one);
                if (one.isEmpty()) return false;
            }
            guardDestroyer = controller;
            List<CardInstance> subs = equipSubstitutes(c, false);       // Y-Dragon Head : l'Union est détruite à sa place
            guardDestroyer = -1;
            boolean may = mayDecline(c);                                        // « you can … instead »
            boolean optional = may || allOptional(c, subs);
            boolean askUnion = !subs.isEmpty() && (subs.size() > 1 || optional) && mayAsk();   // sinon (règle, coût) : d'office
            CardInstance sub = subs.isEmpty() ? null : subs.getFirst();
            if (askUnion)
                sub = select(substituteChooser(c, subs), optional ? substitutePrompt(c, subs) : "ygocraft.select.union_substitute",
                        subs, optional ? 0 : 1, 1).stream().findFirst().orElse(null);
            if (sub != null) {
                payGuard(sub, c);
                useSubstitute(sub, c, may);
                return false;
            }
            if (c.controller() != controller && setInsteadOfDestruction(c)) return false;   // Tiki Soul
            if (destination == ZoneType.GRAVEYARD) askPlaceAsSpell(c, false);
            if (pendulumShield(c)) return false;
            noteDestroyer(c, source);
            events.add(new DuelEvent.CardDestroyed(c.uid, false));
            ZoneType from = c.zone();
            if (from == ZoneType.MONSTER_ZONE && !c.position().isAttack() && c.controller() != controller)
                defenseKills.add(state.turnNumber() + ":" + controller);
            if (from == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() != controller && isSynchro(c))
                synchroKills.add(state.turnNumber() + ":" + controller);
            if (destination == ZoneType.DECK && !stuckOnField(c)) moveBackByEffect(c, ZoneType.DECK, 0);   // 0 = dessus du Deck de son propriétaire
            else if (destination == ZoneType.DECK) moveCard(c, ZoneType.GRAVEYARD, -1);
            else if (destination == ZoneType.GRAVEYARD && !stuckOnField(c) && restricted(c, EffectParts.RestrictionKind.DESTROYED_TO_HAND))
                moveBackByEffect(c, ZoneType.HAND, -1);                          // Last Minute Cancel
            else moveCard(c, destination, -1);
            destroyers.put(c.uid, new int[]{c.incarnation(), controller});
            effectDestroyed.put(c.uid, new int[]{c.incarnation(), state.turnNumber()});
            // « détruite et envoyée du Terrain au Cimetière par un effet de carte contrôlé par … » (Gust, Driving Snow)
            if (c.zone() == ZoneType.GRAVEYARD) events.add(new DuelEvent.SentByEffect(c.uid, from, controller));
            return true;
        }

        @Override public int level(CardInstance c) { return effectiveLevel(c); }

        @Override public void addDestructionShield(CardInstance c) {
            if (c.zone().isOnField()) setCardCounter(c, DESTRUCTION_SHIELD, cardCounter(c, DESTRUCTION_SHIELD) + 1);
        }

        @Override public boolean effectsNegated(CardInstance c) { return DuelEngine.this.effectsNegated(c); }

        @Override public void negateEffectsThisBattlePhase(CardInstance c) {
            if (c.zone().isOnField() && !shielded(c))
                cardCounters.put(c.uid + ":" + NEGATED_BATTLE_PHASE, new int[]{c.incarnation(), state.turnNumber()});
        }

        @Override public boolean negatesTraps(CardInstance c) {
            if (!c.zone().isOnField() || !c.isFaceUp()) return false;
            return effectsOf(c).stream().anyMatch(e -> e.restriction() != null
                    && e.restriction().kind() == EffectParts.RestrictionKind.NEGATE_TRAPS);
        }

        @Override public int[] lastBattle() {
            return lastBattle.isEmpty() ? null : new int[]{lastBattle.getFirst(), lastBattle.size() > 1 ? lastBattle.get(1) : -1, lastAttacker};
        }

        @Override public boolean foughtInLastBattle(CardInstance c) { return c != null && lastBattle.contains(c.uid); }   // null : Jeton détruit (Victory Viper)

        @Override public List<CardInstance> involvedInDamageCalculationThisTurn() {
            List<CardInstance> out = new ArrayList<>();
            for (Map.Entry<Integer, int[]> en : turnBattlers.entrySet()) {
                CardInstance c = state.card(en.getKey());
                if (c != null && c.incarnation() == en.getValue()[0] && en.getValue()[1] == state.turnNumber()) out.add(c);
            }
            return out;
        }

        @Override public int monstersTributedThisTurn(int player) {
            return (int) turnTributesAndDiscards.stream().filter(t -> t[0] == state.turnNumber() && t[1] == player && t[3] == 1).count();
        }

        @Override public int tributedOrDiscardedThisTurn(int player, MonsterRace race) {
            int n = 0;
            for (int[] t : turnTributesAndDiscards)
                if (t[0] == state.turnNumber() && t[1] == player && t[2] == race.ordinal()) n++;
            return n;
        }

        @Override public void atNextStandbyPhase(EffectParts.Resolution r) {
            phaseHooks.add(new Object[]{state.turnNumber(), "standby", source, controller, deferred(r)});
        }

        @Override public void atDamageStepStartsThisTurn(EffectParts.Resolution r) {
            phaseHooks.add(new Object[]{state.turnNumber(), "damage_start", source, controller, deferred(r)});
        }

        @Override public void atStartOfBattlePhase(EffectParts.Resolution r) {
            phaseHooks.add(new Object[]{state.turnNumber(), "battle_start", source, controller, deferred(r)});
        }

        @Override public void atEndOfBattlePhase(EffectParts.Resolution r) {
            phaseHooks.add(new Object[]{state.turnNumber(), "battle_end", source, controller, deferred(r)});
        }

        @Override public void atEndPhaseOfTurn(int turnNumber, EffectParts.Resolution r) {
            phaseHooks.add(new Object[]{turnNumber, "end_phase", source, controller, deferred(r)});
        }

        @Override public void atEndPhase(EffectParts.Resolution r) {
            phaseHooks.add(new Object[]{state.turnNumber(), "end_phase", source, controller, deferred(r)});
        }

        private boolean negatingSummon;                         // Invocation annulée : le monstre n'est pas encore protégé
        private boolean paying;                                 // paiement d'un coût : ce n'est PAS un effet

        Ctx paying() { paying = true; return this; }
        private boolean ruleMaterials;                          // Matériels Synchro : envoyés par la règle, pas par l'effet
        private Collection<CardInstance> fusionExtra = List.of();     // Matériels Fusion permis en plus (Deck, monstre adverse)

        @Override public boolean canBeTargeted(CardInstance c) {
            if (doomed.contains(c.uid) || c.zone() == ZoneType.GRAVEYARD && necrovalleyAppliesTo(c) && !necroImmune()) return false;
            if (shieldedFromOpponentOfSource(c, controller)) return false;                // Metalsilver Armor
            int[] djinn = cardCounters.get(c.uid + ":djinn_shield");                      // Djinn Demolisher of Rituals
            if (djinn != null && djinn[0] == c.incarnation() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && djinn[1] - 1 != controller) return false;
            if (c.data.isMonster() && targetingLocked(controller)) return false;          // Force Resonator
            if (!c.zone().isOnField()) return true;
            return !restricted(c, EffectParts.RestrictionKind.CANNOT_BE_TARGETED)
                    && !(source.data.isMonster() && source.data.monster().hasLevel() && effectiveLevel(source) <= 6
                    && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_TARGETED_BY_LEVEL_6_OR_LOWER_MONSTERS))
                    && !(source.data.isMonster() && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_TARGETED_BY_MONSTERS))
                    && !(source.data.isMonster() && c.controller() != controller && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT_MONSTERS))
                    && !(source.data.isTrap() && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_TARGETED_BY_TRAPS))
                    && !((!source.data.isMonster() || inPendulumZone(source)) && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_TARGETED_BY_SPELLS_TRAPS))
                    && !(source.data.isTrap() && c.controller() != controller && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT_TRAPS))
                    && !(source.data.isMonster() && source.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO
                    && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_TARGETED_BY_SYNCHRO))
                    && (c.controller() == controller || !restricted(c, EffectParts.RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT)
                    && (source.data.isMonster() || !restricted(c, EffectParts.RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT_SPELLS_TRAPS)));
        }

        /** Timegazer Magician : bouclier d'une fois par tour sur chaque carte de la zone Pendule du contrôleur. */
        private boolean pendulumShield(CardInstance c) {
            if (!inPendulumZone(c)) return false;
            if (pendulumWardTurn[DuelState.opponentOf(controller)] == state.turnNumber()) return true;   // Pendulum Impenetrable
            if (c.controller() == controller) return false;
            boolean guard = state.player(c.controller()).monsters().stream().anyMatch(m -> m.isFaceUp() && !effectsNegated(m)
                    && hasOwnRule(m, EffectParts.RestrictionKind.PENDULUM_ZONE_SHIELD));
            if (!guard) return false;
            int[] used = pendulumShielded.get(c.uid);
            if (used != null && used[0] == c.incarnation() && used[1] == state.turnNumber()) return false;
            pendulumShielded.put(c.uid, new int[]{c.incarnation(), state.turnNumber()});
            return true;
        }

        @Override public boolean destroyAnywhere(CardInstance c) {
            if (c.zone().isOnField()) return destroy(c);
            if (c.zone() != ZoneType.HAND && c.zone() != ZoneType.DECK) return false;
            ZoneType from = c.zone();
            noteDestroyer(c, source);
            events.add(new DuelEvent.CardDestroyed(c.uid, false));
            moveCard(c, ZoneType.GRAVEYARD, -1);
            destroyers.put(c.uid, new int[]{c.incarnation(), controller});
            effectDestroyed.put(c.uid, new int[]{c.incarnation(), state.turnNumber()});
            if (from == ZoneType.DECK) deckSent(c);
            events.add(new DuelEvent.SentByEffect(c.uid, from, controller));
            return true;
        }

        /** Destiny HERO - Departed : un effet qui l'enverrait de la main ou du Deck au Cimetière la bannit. */
        private ZoneType graveOrBanish(CardInstance c) {
            return !paying && (c.zone() == ZoneType.HAND || c.zone() == ZoneType.DECK) && hasOwnRule(c, EffectParts.RestrictionKind.DEPARTED_BANISH)
                    ? ZoneType.BANISHED : ZoneType.GRAVEYARD;
        }

        @Override public void discard(CardInstance c) {
            if (c.zone() != ZoneType.HAND) return;
            events.add(new DuelEvent.CardDiscarded(c.uid, c.controller()));
            moveCard(c, graveOrBanish(c), -1);
            costSent(c);
            if (!paying) events.add(new DuelEvent.SentByEffect(c.uid, ZoneType.HAND, controller));
        }

        @Override public boolean banishedByOpponent(CardInstance c) {
            int[] by = banishedBy.get(c.uid);
            return c.zone() == ZoneType.BANISHED && by != null && by[0] == c.incarnation() && by[1] != c.owner;
        }

        @Override public boolean chainedInMainPhase1() { return mainPhase1ChainTurn == state.turnNumber(); }

        @Override public List<Integer> adjacentFreeZones(CardInstance m) {
            if (m.zone() != ZoneType.MONSTER_ZONE || m.sequence() >= PlayerState.MONSTER_ZONES) return List.of();
            return java.util.stream.IntStream.of(m.sequence() - 1, m.sequence() + 1)
                    .filter(z -> z >= 0 && z < PlayerState.MONSTER_ZONES && state.player(m.controller()).monsterZoneUsable(z)).boxed().toList();
        }

        @Override public boolean moveToAdjacentZone(CardInstance m) {
            List<Integer> zones = adjacentFreeZones(m);
            if (zones.isEmpty() || shielded(m)) return false;
            // « left » = du point de vue du contrôleur du monstre
            int i = zones.size() == 1 ? 0 : chooseOption(controller, "ygocraft.select.zone_side", List.of("ygocraft.option.left", "ygocraft.option.right"));
            silentMutation = true;
            state.moveMonsterZone(m, zones.get(i));
            return true;
        }

        @Override public void removeAllCounters() {
            silentMutation = true;
            for (CardInstance c : state.allCards())
                if (c.zone().isOnField())
                    for (String key : List.of(EffectContext.A_COUNTER, SHOWN_COUNTER + "counter", SHOWN_COUNTER + "spell", EffectContext.FOG_COUNTER, EffectContext.ICE_COUNTER))
                        cardCounters.remove(c.uid + ":" + key);
        }

        @Override public boolean returnTrapMonsterToSet(CardInstance c) {
            int zone = state.player(c.controller()).freeSpellTrapZone();
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isTrapMonster() || zone < 0 || shielded(c)) return false;
            moveCard(c, ZoneType.SPELL_TRAP_ZONE, zone, c.controller());
            c.setFaceUp(false);
            c.setTurnPlaced(state.turnNumber());
            events.add(new DuelEvent.SpellTrapSet(c.uid, c.controller()));
            return true;
        }

        @Override public void banishFaceDown(CardInstance c) {
            if (shielded(c) || necroLocked(c) || c.zone() == ZoneType.GRAVEYARD && !canBanishFromGraveyard()) return;
            if (!paying && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_BANISHED) || banishForbidden(controller)) return;
            moveCard(c, ZoneType.BANISHED, -1);
            if (c.zone() == ZoneType.BANISHED) c.setFaceUp(false);
        }

        @Override public void returnToHandAtStandby(CardInstance c, int player, int n) {
            silentMutation = true;
            standbyReturns.add(new Object[]{c, c.incarnation(), player, n, source});
        }

        @Override public boolean myMonsterReturnedByOpponent(DuelEvent.CardMoved e) {
            int[] who = fieldToHand.get(e);
            return who != null && who[0] == 1 - controller && who[1] == controller;
        }

        @Override public void giveToHandOf(CardInstance c, int player) {
            ZoneType from = c.zone();
            state.lend(c, ZoneType.HAND, player);
            events.add(new DuelEvent.CardMoved(c.uid, from, ZoneType.HAND));
            if (from == ZoneType.DECK || from == ZoneType.GRAVEYARD) additionSeen[player] = true;
        }

        @Override public void borrowToHand(CardInstance c, int damage) {
            ZoneType from = c.zone();
            state.lend(c, ZoneType.HAND, controller);
            events.add(new DuelEvent.CardMoved(c.uid, from, ZoneType.HAND));
            if (from == ZoneType.DECK || from == ZoneType.GRAVEYARD) additionSeen[controller] = true;
            borrowed.add(new Object[]{c, c.incarnation(), damage});
        }

        @Override public CardInstance shuffleIntoDeckOf(CardInstance c, int player) {
            if (state.card(c.uid) != c) return null;                                    // déjà partie (Bait Doll copiée par Serial Spell) : ne pas la dupliquer
            if (shielded(c) || necroLocked(c) || stuckOnField(c)) return null;
            return toDeck(c, player);
        }

        @Override public void shuffleIntoDeckByRule(CardInstance c) {
            if (state.card(c.uid) == c && !stuckOnField(c)) toDeck(c, c.owner);
        }

        private CardInstance toDeck(CardInstance c, int player) {
            if (banishedIfItLeaves(c, ZoneType.DECK) || graveToDeckBanished(c)) { moveCard(c, ZoneType.BANISHED, -1); return null; }
            if (c.zone().isOnField() && marked(deckBottomOnLeave, c)) { sendToDeckBottom(c); return null; }
            ZoneType from = c.zone();
            if (from.isOnField()) onLeaveField(c);
            CardInstance moved = state.lend(c, ZoneType.DECK, player);
            carryLeaveInfo(c, moved);                                                  // nouvelle instance dans le Deck
            events.add(new DuelEvent.CardMoved(moved.uid, from, moved.zone()));   // Extra Deck pour une Synchro
            returnedByEffect(moved, from);
            state.shuffleDeck(player, rng);
            return moved;
        }

        @Override public CardInstance shuffleFaceUpIntoDeckOf(CardInstance c, int player) {
            CardInstance moved = shuffleIntoDeckOf(c, player);
            if (moved != null) moved.setFaceUp(true);
            return moved;
        }

        @Override public boolean equipSelfTo(CardInstance holder) {
            int zone = state.player(controller).freeSpellTrapZone();
            if ((source.zone() != ZoneType.MONSTER_ZONE && source.zone() != ZoneType.GRAVEYARD) || holder == null || holder.zone() != ZoneType.MONSTER_ZONE
                    || !holder.isFaceUp() || zone < 0) return false;
            moveCard(source, ZoneType.SPELL_TRAP_ZONE, zone, controller);
            source.setFaceUp(true);
            source.setEquippedTo(holder.uid);
            equipBonus.put(source.uid, new int[]{holder.uid, 0, 0});
            events.add(new DuelEvent.Equipped(source.uid, holder.uid));
            return true;
        }

        @Override public boolean faceDownAllowed() { return !noFaceDown(); }

        /** Light of Intervention, ou Searchlightman contre le joueur de cet effet. */
        private boolean noFaceDown() { return faceDownForbidden() || cannotSet(controller); }

        @Override public boolean hideAmong(CardInstance monster, List<CardInstance> fromDeck) {
            if (monster.zone() != ZoneType.MONSTER_ZONE || monster.sequence() >= PlayerState.MONSTER_ZONES || noFaceDown()) return false;
            int player = monster.controller();
            List<Integer> zones = new ArrayList<>(List.of(monster.sequence()));
            for (int i = 0; i < PlayerState.MONSTER_ZONES && zones.size() <= fromDeck.size(); i++)
                if (state.player(player).monsterZoneUsable(i)) zones.add(i);
            if (zones.size() <= fromDeck.size() || !state.player(player).roomForMonster(1 - fromDeck.size())) return false;
            silentMutation = true;
            monster.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
            checkStateBased();                                  // ses Cartes d'Équipement sont détruites
            // aucun événement de déplacement : il dirait à l'adversaire quelles cartes viennent du Deck
            List<CardInstance> hidden = new ArrayList<>(List.of(monster));
            for (int i = 0; i < fromDeck.size(); i++) {
                CardInstance hat = fromDeck.get(i);
                // EDOPro : REMOVE_ATTRIBUTE / REMOVE_RACE / STATUS_NO_LEVEL → ni Attribut, ni Type (null), ni Niveau (0)
                hat.disguise(CardData.monster(hat.data.id(), hat.data.name(), new com.ygocraft.engine.card.MonsterData(
                        com.ygocraft.engine.card.MonsterFrame.NORMAL, Set.of(), null, null, 0, 0, 0), ""));
                inDuelStamp = -1;
                state.moveCard(hat, ZoneType.MONSTER_ZONE, player, zones.get(i + 1));
                hat.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
                hat.setTurnPlaced(state.turnNumber());
                hidden.add(hat);
            }
            // EDOPro : Invoquées Spécialement (on peut répondre à l'Invocation) et montrées à l'adversaire, AVANT le mélange
            for (int i = 1; i < hidden.size(); i++) {
                CardInstance hat = hidden.get(i);
                events.add(new DuelEvent.CardRevealed(player, hat.uid, hat.data.id()));
                events.add(new DuelEvent.Summoned(hat.uid, player, SummonType.SPECIAL));
            }
            for (int i = zones.size() - 1; i > 0; i--) java.util.Collections.swap(zones, i, rng.nextInt(i + 1));
            boolean attacked = pendingAttack != null && pendingAttack[1] == monster.uid;
            state.shuffleFaceDown(hidden, zones);
            if (attacked) pendingAttack[1] = monster.uid;       // rejeu ensuite : le nombre de monstres a changé
            state.shuffleDeck(player, rng);
            return true;
        }

        @Override public List<CardInstance> myMonstersDestroyedByBattleThisTurn() {
            return battleKills.values().stream().flatMap(List::stream).distinct().map(state::card)
                    .filter(c -> c != null && c.owner == controller && c.zone() == ZoneType.GRAVEYARD).toList();
        }

        @Override public int battleLossCount(int player) { return (int) battleLosses.stream().skip(battlePhaseLosses).filter(l -> (int) l[1] == player).count(); }

        @Override public List<CardInstance> battleLossesThisTurn() {
            return battleLosses.stream().filter(l -> (int) l[1] == controller).map(l -> (CardInstance) l[0]).toList();
        }

        @Override public boolean sentToGraveyardByOpponentThisTurn(CardInstance c) {
            if (c.zone() != ZoneType.GRAVEYARD || c.owner != controller) return false;
            for (int[] s : new int[][]{sentByEffect.get(c.uid), sentFromFieldByEffect.get(c.uid)})
                if (s != null && s[0] == c.incarnation() && s[1] == state.turnNumber() && s[2] == 1 - controller) return true;
            return false;
        }

        @Override public boolean sentByOpponentFromMyPossessionThisTurn(CardInstance c) {
            if (!sentToGraveyardByOpponentThisTurn(c)) return false;
            int[] s = sentByEffect.get(c.uid);
            boolean fromField = s == null || s[0] != c.incarnation() || ZoneType.values()[s[3]].isOnField();
            return !fromField || controllerWhenItLeftTheField(c) == c.owner;
        }

        @Override public void returnToHandAtEndOfTurn(CardInstance c) {
            silentMutation = true;
            endOfTurnReturns.add(new Object[]{c, c.incarnation()});
        }

        @Override public void specialSummonAtNextStandby(CardInstance c, int player, BattlePosition position) {
            silentMutation = true;
            standbySummons.add(new Object[]{c, c.incarnation(), player, position, state.turnNumber()});
        }

        @Override public ZoneType arrivedFrom(CardInstance c) {
            Object[] a = arrivedFrom.get(c.uid);
            return a != null && (int) a[1] == c.incarnation() ? (ZoneType) a[0] : null;
        }

        @Override public boolean canBanishFromGraveyard() { return canBanishFromGraveyard(controller); }

        @Override public boolean canBanishFromGraveyard(int player) {
            if (ruleActive(EffectParts.RestrictionKind.NECROVALLEY) || banishForbidden(player)) return false;
            for (CardInstance src : state.allCards()) {
                if (!src.zone().isOnField() || !src.isFaceUp() || src.controller() == player || effectsNegated(src)) continue;
                for (EffectDefinition e : effectsOf(src))
                    if (e.restriction() != null && e.restriction().kind() == EffectParts.RestrictionKind.OPPONENT_CANNOT_BANISH_FROM_GRAVEYARD) return false;
            }
            return true;
        }

        @Override public boolean canBeSpecialSummonedWithout(CardInstance c, CardInstance gone) {
            consideredGone = gone;
            try {
                return canBeSpecialSummoned(c);
            } finally {
                consideredGone = null;
            }
        }

        @Override public boolean canBeSpecialSummonedWithout(CardInstance c, CardInstance gone, int player) {
            consideredGone = gone;
            try {
                return canBeSpecialSummonedBy(c, player, BattlePosition.FACE_UP_ATTACK)
                        || canBeSpecialSummonedBy(c, player, BattlePosition.FACE_UP_DEFENSE);
            } finally {
                consideredGone = null;
            }
        }

        @Override public List<com.ygocraft.engine.card.CardData> specialSummonsThisTurn(int player) {
            return specialSummons.stream().filter(s -> (int) s[0] == state.turnNumber() && (int) s[1] == player)
                    .map(s -> (com.ygocraft.engine.card.CardData) s[2]).toList();
        }

        @Override public int gainedCopies(CardInstance c, long cardId) {
            return (int) gainedEffects.getOrDefault(c.uid, List.of()).stream()
                    .filter(g -> g[0] == c.incarnation() && g.length > 4 && g[2] == cardId).count();
        }

        @Override public boolean wasSpecialSummoned(CardInstance c) {
            int[] s = turnSummons.get(c.uid);
            return s != null && s[0] == c.incarnation() && s[2] == 1;
        }

        @Override public int pendulumScale(CardInstance c) { return scaleOf(c); }

        @Override public void shiftPendulumScale(CardInstance c, int delta) {
            silentMutation = true;
            int[] old = scaleShifts.get(c.uid);
            scaleShifts.put(c.uid, new int[]{c.incarnation(), delta + (old != null && old[0] == c.incarnation() ? old[1] : 0)});
        }

        @Override public void setPendulumScaleThisTurn(CardInstance c, int scale, boolean lostIfNegated) {
            scaleTurnShifts.remove(c.uid);          // « becomes N » écrase les gains d'avant
            silentMutation = true;
            scaleOverrides.put(c.uid, new int[]{c.incarnation(), state.turnNumber(), scale, lostIfNegated ? 1 : 0});
        }

        @Override public SummonType summonTypeThisTurn(CardInstance c) {
            int[] s = turnSummons.get(c.uid);
            return s != null && s[0] == c.incarnation() && s[1] == state.turnNumber() ? SummonType.values()[s[3]] : null;
        }

        @Override public int directAttackSources(CardInstance c) { return restrictions(c, EffectParts.RestrictionKind.CAN_ATTACK_DIRECTLY); }

        @Override public boolean destroyedByEffectOf(int uid, CardInstance by) { return Integer.valueOf(by.uid).equals(effectDestroyer.get(uid)); }

        @Override public List<CardInstance> fusionMaterialsUsed(CardInstance fusion) {
            Object[] f = fusions.get(fusion.uid);
            if (f == null || (int) f[0] != fusion.incarnation()) return List.of();
            return ((List<?>) f[1]).stream().map(u -> state.card((Integer) u)).filter(java.util.Objects::nonNull).toList();
        }

        @Override public boolean fusedWithPendulumSummoned(CardInstance fusion) {
            return Integer.valueOf(fusion.incarnation()).equals(pendulumFusions.get(fusion.uid));
        }

        @Override public boolean wasPendulumSummoned(CardInstance c) {
            int[] s = turnSummons.get(c.uid);
            return s != null && s[0] == c.incarnation() && s[3] == SummonType.PENDULUM.ordinal();
        }

        @Override public boolean summonedByOwnProcedure(CardInstance c) {
            return Integer.valueOf(c.incarnation()).equals(procedureSummons.get(c.uid));
        }

        @Override public boolean destroyedOnFieldByOpponentThisTurn(CardInstance c) {
            if (myMonstersDestroyedByBattleThisTurn().contains(c)) return true;
            int[] s = sentByEffect.get(c.uid);     // absent : envoyé sans destruction (sentFromFieldByEffect)
            return s != null && sentToGraveyardByOpponentThisTurn(c) && s[3] == ZoneType.MONSTER_ZONE.ordinal();
        }

        @Override public boolean canBeSpecialSummonedFromExtra(CardInstance c) {
            return !com.ygocraft.engine.summon.MaterialRules.fusionFirst(c.data) && canBeFusionSummoned(c);
        }

        @Override public boolean controlsUniqueCopy(CardInstance c) { return uniqueCopyControlled(c, controller); }

        @Override public boolean canBeFusionSummoned(CardInstance c) {
            return c.zone() == ZoneType.EXTRA_DECK && c.owner == controller && !prohibited(c) && !onlySynchroBan(controller) && !summonForbidden(true, controller)
                    && !summonBlocked(c, controller) && !warlordsForbid(c, controller)
                    // conditions propres à la carte (Number C88, Number 22) : la procédure ignorée ne les lève pas
                    && specialSummonConditionMet(c, controller)
                    && !(hasOwnRule(c, EffectParts.RestrictionKind.SPECIAL_SUMMONED_ONLY_BY)
                            && !(source != c && ownRuleAllows(c, EffectParts.RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, source)))
                    && !hasOwnRule(c, EffectParts.RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY)
                    && !hasOwnRule(c, EffectParts.RestrictionKind.SPECIAL_SUMMONED_ONLY_BY_PENDULUM)
                    && !com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, controller, c.data, false).isEmpty();
        }

        @Override public boolean canStillEnterBattlePhase() {
            return state.turnNumber() > 1 && noBattlePhaseTurn != state.turnNumber() && !battlePhaseBarred();
        }

        @Override public int restrictionCount(CardInstance c, EffectParts.RestrictionKind kind) { return restrictions(c, kind); }

        @Override public boolean hasDirectAttack(CardInstance c) { return restricted(c, EffectParts.RestrictionKind.CAN_ATTACK_DIRECTLY); }

        @Override public boolean specialSummonFromExtra(CardInstance c, BattlePosition position) {
            if (!canBeSpecialSummonedFromExtra(c)) return false;
            List<Integer> allowed = com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, controller, c.data, false);
            if (allowed.isEmpty()) return false;
            moveCard(c, ZoneType.MONSTER_ZONE, allowed.getFirst(), controller);
            c.setPosition(position);
            c.setTurnPlaced(state.turnNumber());
            c.markSummonedThisTurn();
            events.add(new DuelEvent.Summoned(c.uid, controller, SummonType.SPECIAL));
            return true;
        }

        private boolean stillFusionMaterial(CardInstance c) {
            return c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == controller
                    && Integer.valueOf(c.incarnation()).equals(fusionMaterials.get(c.uid));
        }

        @Override public List<CardInstance> fusionMaterialsInGraveyard() {
            return state.player(controller).graveyard().stream().filter(this::stillFusionMaterial).toList();
        }

        @Override public List<CardInstance> synchroMaterialsInGraveyard(CardInstance synchro) {
            return synchroMaterials.getOrDefault(synchro.uid, List.of()).stream().map(m -> {
                CardInstance c = state.card(m[0]);
                return c != null && c.zone() == ZoneType.GRAVEYARD && c.incarnation() == m[1] ? c : null;
            }).filter(java.util.Objects::nonNull).toList();
        }

        @Override public int synchroMaterialCount(CardInstance c) {
            return Integer.valueOf(c.incarnation()).equals(synchroSummoned.get(c.uid)) ? synchroMaterials.getOrDefault(c.uid, List.of()).size() : 0;
        }

        @Override public boolean xyzSummonable(CardInstance xyz, List<CardInstance> materials) {
            return xyzAllowed(xyz) && xyz.data.monster().isXyz() && materials.stream().allMatch(c -> c.zone() == ZoneType.MONSTER_ZONE
                    && c.isFaceUp() && c.controller() == controller && !c.isToken()) && xyzFits(xyz, materials)
                    && !com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, controller, xyz.data, false,
                    materials.stream().map(c -> c.uid).collect(java.util.stream.Collectors.toSet())).isEmpty();
        }

        @Override public boolean xyzSummon(CardInstance xyz, List<CardInstance> materials, BattlePosition position) {
            if (!xyzSummonable(xyz, materials)) return false;
            int zone = com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, controller, xyz.data, false,
                    materials.stream().map(c -> c.uid).collect(java.util.stream.Collectors.toSet())).getFirst();
            placeXyz(controller, xyz, materials, zone);
            xyz.setPosition(position);
            return true;
        }

        @Override public boolean xyzSummonOver(CardInstance xyz, CardInstance material, BattlePosition position) {
            if (!xyzAllowed(xyz) || material.zone() != ZoneType.GRAVEYARD) return false;
            List<Integer> zones = com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, controller, xyz.data, false);
            if (zones.isEmpty()) return false;
            placeProcedureMonster(xyz, zones.getFirst(), controller, SummonType.XYZ);
            xyz.setPosition(position);
            attachMaterial(material, xyz);
            noteMaterials(xyz, List.of(material.data));
            return true;
        }

        @Override public boolean xyzSummonOnMonster(CardInstance xyz, CardInstance base, BattlePosition position) {
            if (!xyzAllowed(xyz) || base.zone() != ZoneType.MONSTER_ZONE || !base.isFaceUp() || base.controller() != controller
                    || base.isToken() || !xyzUsable(List.of(base)) || !xyzMaterialsAllowed(xyz, List.of(base))) return false;
            List<Integer> zones = com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, controller, xyz.data, false, Set.of(base.uid));
            if (zones.isEmpty()) return false;
            silentMutation = true;
            placeXyz(controller, xyz, List.of(base), zones.getFirst(), true);
            xyz.setPosition(position);
            return true;
        }

        @Override public boolean rankUpSummonable(CardInstance xyz, CardInstance base) {
            String only = rankUpOnlyFrom(xyz.data);
            if (only != null && !(source.data.isSpell() && source.data.name().contains("Rank-Up-Magic")
                    && com.ygocraft.engine.effect.Filters.hasName(base, only))) return false;
            return xyzAllowed(xyz) && xyz.data.monster().isXyz() && base.zone() == ZoneType.MONSTER_ZONE && base.isFaceUp()
                    && base.controller() == controller && base.data.monster().isXyz() && !base.isToken()
                    && xyzUsable(List.of(base)) && xyzMaterialsAllowed(xyz, List.of(base))
                    && !com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, controller, xyz.data, false, Set.of(base.uid)).isEmpty();
        }

        @Override public boolean rankUpSummon(CardInstance xyz, CardInstance base, BattlePosition position) {
            if (!rankUpSummonable(xyz, base)) return false;
            silentMutation = true;
            placeXyz(controller, xyz, List.of(base),
                    com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, controller, xyz.data, false, Set.of(base.uid)).getFirst(), true);
            xyz.setPosition(position);
            return true;
        }

        private boolean xyzAllowed(CardInstance c) {
            return c.zone() == ZoneType.EXTRA_DECK && c.owner == controller && !prohibited(c) && !summonForbidden(true, controller)
                    && !summonBlocked(c, controller) && !warlordsForbid(c, controller) && !xyzBarred(controller, source)
                    && summonConditionMet(c, controller);
        }

        @Override public void oneSummonWithoutTributeThisTurn(EffectParts.CardFilter affected) {
            restrictThisTurn(EffectParts.RestrictionKind.ONE_SUMMON_WITHOUT_TRIBUTES, affected);
        }

        @Override public void reduceNextNormalSummonTributes() {
            silentMutation = true;
            oneFewerTributeTurn[controller] = state.turnNumber();
        }

        @Override public int materialsWhenItLeftTheField(CardInstance c) { return leftFieldMaterials.getOrDefault(c, 0); }

        @Override public boolean summonedOrSetThisTurn(CardInstance c) {
            int[] a = arrivedThisTurn.get(c.uid);
            return a != null && a[0] == c.incarnation() && a[1] == state.turnNumber();
        }

        @Override public List<List<CardInstance>> synchroMaterialSets(CardInstance synchro) {
            return synchro.zone() == ZoneType.EXTRA_DECK && synchro.owner == controller ? synchroSets(controller, synchro) : List.of();
        }

        @Override public boolean synchroPossibleWith(CardInstance synchro, List<CardInstance> materials) {
            return synchro.zone() == ZoneType.EXTRA_DECK && synchro.owner == controller && synchroFits(synchro, materials);
        }

        @Override public boolean specialSummonTreatedAsSynchro(CardInstance synchro, BattlePosition position) {
            if (!canBeSpecialSummonedFromExtra(synchro) || ruleActive(EffectParts.RestrictionKind.NO_SYNCHRO_SUMMONS)
                    || state.turnNumber() <= noSynchroXyzUntil) return false;
            List<Integer> allowed = com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, controller, synchro.data, false);
            if (allowed.isEmpty()) return false;
            placeProcedureMonster(synchro, allowed.getFirst(), controller, SummonType.SYNCHRO);
            synchro.setPosition(position);
            synchroSummoned.put(synchro.uid, synchro.incarnation());
            return true;
        }

        @Override public boolean synchroSummon(CardInstance synchro, List<CardInstance> materials, BattlePosition position) {
            if (synchroMaterialSets(synchro).stream().noneMatch(s -> s.size() == materials.size() && s.containsAll(materials))) return false;
            int zone = com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, controller, synchro.data, synchro.isFaceUp(),
                    materials.stream().map(c -> c.uid).collect(java.util.stream.Collectors.toSet())).getFirst();
            List<EffectParts.RestrictionKind> granted = materialGrants(materials);
            noteSynchroAttributes(synchro, materials);
            boolean guarded = materialProtects(materials, synchro);
            ruleMaterials = true;
            materials.forEach(c -> moveCard(c, ZoneType.GRAVEYARD, -1));
            ruleMaterials = false;
            recordSynchroMaterials(synchro, materials);
            placeProcedureMonster(synchro, zone, controller, SummonType.SYNCHRO);
            noteMaterials(synchro, materials.stream().map(c -> c.data).toList());
            if (guarded) guardedSummons.put(synchro.uid, synchro.incarnation());
            synchro.setPosition(position);
            synchroSummoned.put(synchro.uid, synchro.incarnation());
            applySynchroGrants(synchro, controller, granted);
            return true;
        }

        @Override public boolean destroyedDefenseMonsterThisTurn() { return defenseKills.contains(state.turnNumber() + ":" + controller); }

        @Override public boolean allSynchroMaterialsInGraveyard(CardInstance synchro) {
            List<int[]> all = synchroMaterials.getOrDefault(synchro.uid, List.of());
            return !all.isEmpty() && synchroMaterialsInGraveyard(synchro).size() == all.size();
        }

        @Override public boolean wasFusionMaterialOf(CardInstance material, CardInstance fusion) {
            Object[] f = fusions.get(fusion.uid);           // incarnation + 1 : la Fusion vient de quitter le Terrain
            return f != null && (int) f[0] + 1 == fusion.incarnation() && ((List<?>) f[1]).contains(material.uid) && stillFusionMaterial(material);
        }

        @Override public int successfulSummonsThisTurn(int player) { return successTurn[player] == state.turnNumber() ? successCount[player] : 0; }

        @Override public int summonOccasionsThisTurn(int player) { return successTurn[player] == state.turnNumber() ? occasionCount[player] : 0; }

        @Override public boolean hasSummonedThisTurn(int player) { return lastSummonTurn[player] == state.turnNumber(); }

        @Override public List<CardInstance> fusionMaterialsOf(CardInstance fusion) {
            Object[] f = fusions.get(fusion.uid);
            if (f == null || (int) f[0] != fusion.incarnation()) return List.of();
            List<CardInstance> out = new ArrayList<>();
            for (Object uid : (List<?>) f[1]) {
                CardInstance m = state.card((Integer) uid);
                if (!stillFusionMaterial(m)) return List.of();
                out.add(m);
            }
            return out;
        }

        @Override public boolean controlCanChange() { return !ruleActive(EffectParts.RestrictionKind.CONTROL_TO_OWNERS); }

        @Override public boolean takeControlWhileOnField(CardInstance monster) {
            int was = monster.controller();
            if (was == controller || !source.zone().isOnField() || !takeControl(monster, null)) return false;
            controlLinks.put(source.uid, new Object[]{monster, monster.incarnation(), was});
            return true;
        }

        @Override public boolean takeControlBoundTo(CardInstance monster, CardInstance card) {
            int was = monster.controller();
            if (was == controller || !card.zone().isOnField() || !takeControl(monster, null)) return false;
            controlLinks.put(card.uid, new Object[]{monster, monster.incarnation(), was});
            return true;
        }

        @Override public void releaseControlOf(CardInstance card) { releaseControl(card.uid); }

        @Override public boolean equipSwitchingControl(CardInstance card, CardInstance monster) {
            int seq = state.player(controller).freeSpellTrapZone(), was = monster.controller();
            if (seq < 0 || monster.zone() != ZoneType.MONSTER_ZONE || shielded(monster)) return false;
            ZoneType from = card.zone();
            CardInstance placed = state.moveCard(card, ZoneType.SPELL_TRAP_ZONE, controller, seq);
            placed.setFaceUp(true);
            events.add(new DuelEvent.CardMoved(placed.uid, from, ZoneType.SPELL_TRAP_ZONE));
            placed.setEquippedTo(monster.uid);
            events.add(new DuelEvent.Equipped(placed.uid, monster.uid));
            if (!controlLocked(monster) && controlCanChange() && state.switchControl(monster, 1 - was)) {
                events.add(new DuelEvent.ControlChanged(monster.uid, was, 1 - was));
                controlLinks.put(placed.uid, new Object[]{monster, monster.incarnation(), was});
            }
            return true;
        }

        @Override public boolean takeControlWhileFaceUp(CardInstance monster) {
            if (!source.isFaceUp() || !takeControlWhileOnField(monster)) return false;
            controlLinks.put(source.uid, new Object[]{monster, monster.incarnation(), controlLinks.get(source.uid)[2], true});
            return true;
        }

        @Override public boolean tributesAllowed() { return !ruleActive(EffectParts.RestrictionKind.NO_TRIBUTES); }

        @Override public void stopAttackOf(CardInstance attacker) {
            if (pendingAttack == null || pendingAttack[0] != attacker.uid || shielded(attacker)) return;
            silentMutation = true;
            recordAttackEnd();
            pendingAttack = null;
            replayAttacker = -1;
        }

        @Override public boolean negateAttack() {
            if (pendingAttack == null) return false;
            CardInstance attacking = state.card(pendingAttack[0]);
            if (attacking != null && shielded(attacking)) return false;      // insensible à cet effet (Wildheart contre un Piège)
            silentMutation = true;
            recordAttackEnd();
            if (attacking != null) {
                CardInstance aimed = pendingAttack[1] == Action.DeclareAttack.DIRECT ? null : state.card(pendingAttack[1]);
                negatedAttacker = new int[]{attacking.uid, attacking.incarnation(), state.turnNumber(),
                        aimed == null ? -1 : aimed.uid, aimed == null ? -1 : aimed.incarnation()};
                events.add(new DuelEvent.AttackNegated(attacking.uid, aimed == null ? -1 : aimed.uid));
            }
            pendingAttack = null;
            replayAttacker = -1;
            return true;
        }

        @Override public CardInstance negatedAttacker() {
            CardInstance c = negatedAttacker == null || state.phase() != Phase.BATTLE ? null : state.card(negatedAttacker[0]);
            return c != null && c.incarnation() == negatedAttacker[1] && negatedAttacker[2] == state.turnNumber() && c.zone() == ZoneType.MONSTER_ZONE ? c : null;
        }

        @Override public CardInstance negatedAttackTarget() {
            if (negatedAttacker() == null || negatedAttacker[3] < 0) return null;
            CardInstance c = state.card(negatedAttacker[3]);
            return c != null && c.incarnation() == negatedAttacker[4] && c.zone() == ZoneType.MONSTER_ZONE ? c : null;
        }

        @Override public boolean battledThisBattlePhase(CardInstance c) {
            return Integer.valueOf(c.incarnation()).equals(phaseBattlers.get(c.uid));
        }

        @Override public List<CardInstance> directAttackersThisBattlePhase() {
            return directDeclarations.stream().map(a -> {
                CardInstance c = state.card(a[0]);
                return c != null && c.incarnation() == a[1] ? c : null;
            }).toList();
        }

        @Override public boolean anotherMonsterAttackedThisTurn(CardInstance c) {
            return attackedOnTurn.entrySet().stream().anyMatch(a -> a.getValue() == state.turnNumber() && a.getKey() != c.uid);
        }

        @Override public boolean anotherMonsterAttackedThisBattlePhase(CardInstance c) {
            return battleAttackers.stream().anyMatch(uid -> uid != c.uid);
        }

        @Override public boolean summonedThisTurn(CardInstance c) {
            int[] s = turnSummons.get(c.uid);
            return s != null && s[0] == c.incarnation() && s[1] == state.turnNumber();
        }

        @Override public boolean normalOrSpecialSummonedThisTurn(CardInstance c) {
            return summonedThisTurn(c) && Integer.valueOf(state.turnNumber()).equals(normalOrSpecialTurn.get(c.uid));
        }

        @Override public com.ygocraft.engine.card.Attribute attribute(CardInstance c) { return attributeOf(c); }

        @Override public boolean hasAttribute(CardInstance c, com.ygocraft.engine.card.Attribute a) {
            if (attributeOf(c) == a) return true;
            return switch (a) {
                case DARK -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && !effectsNegated(c)
                        && hasOwnRule(c, EffectParts.RestrictionKind.ALSO_DARK);      // Light and Darkness Dragon
                case WIND, WATER, FIRE, EARTH -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                        && (restrictions(c, EffectParts.RestrictionKind.ALSO_BASIC_ATTRIBUTES) > 0
                        || a == com.ygocraft.engine.card.Attribute.WIND && !effectsNegated(c) && hasOwnRule(c, EffectParts.RestrictionKind.ALSO_WIND));
                case LIGHT -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && !effectsNegated(c)
                        && hasOwnRule(c, EffectParts.RestrictionKind.ALSO_LIGHT);     // Sphere of Chaos
                default -> false;
            };
        }

        @Override public void changeAttribute(CardInstance c, com.ygocraft.engine.card.Attribute a, boolean thisTurnOnly) {
            attributeChanges.put(c.uid, new int[]{c.incarnation(), ++clock, a.ordinal(), thisTurnOnly ? state.turnNumber() : Integer.MAX_VALUE});
            if (!thisTurnOnly) setCardCounter(c, NEW_ATTRIBUTE, a.ordinal() + 1);     // marqueur à l'écran
        }

        @Override public int synchroMaterialAttributeCount(CardInstance synchro, com.ygocraft.engine.card.MonsterRace race) {
            if (!Integer.valueOf(synchro.incarnation()).equals(synchroSummoned.get(synchro.uid))) return 0;
            return Integer.bitCount(synchroRaceAttributes.getOrDefault(synchro.uid, Map.of()).getOrDefault(race, 0));
        }

        @Override public int synchroMaterialAttributes(CardInstance synchro, com.ygocraft.engine.card.Attribute a) {
            int[] n = synchroAttributeCounts.get(synchro.uid);
            return n == null || !Integer.valueOf(synchro.incarnation()).equals(synchroSummoned.get(synchro.uid)) ? 0 : n[a.ordinal()];
        }

        @Override public boolean synchroUsedAttribute(CardInstance synchro, com.ygocraft.engine.card.Attribute a) {
            return Integer.valueOf(synchro.incarnation()).equals(synchroSummoned.get(synchro.uid))
                    && (synchroAttributes.getOrDefault(synchro.uid, 0) & 1 << a.ordinal()) != 0;
        }

        @Override public Map<CardInstance, BattlePosition> banishedCardsForSummon(CardInstance c) {
            Map<CardInstance, BattlePosition> out = new java.util.LinkedHashMap<>();
            for (int[] b : procedureBanished.getOrDefault(c.uid, List.of())) {
                CardInstance x = state.card(b[0]);
                if (x != null && x.zone() == ZoneType.BANISHED && x.incarnation() == b[1]) out.put(x, BattlePosition.values()[b[2]]);
            }
            return out;
        }

        @Override public void declareAttribute(com.ygocraft.engine.card.Attribute attribute) {
            setCardCounter(source, "shown_attribute", attribute.ordinal() + 1);
            attributeStamps.put(source.uid, new int[]{source.incarnation(), ++clock, attribute.ordinal()});
        }

        @Override public int rollDie() { return rollDieFor(controller); }

        /**
         * Résultat tiré une seule fois puis rejoué à l'identique quand le script est relancé après un choix ; Dice Re-Roll :
         * le joueur qui en a le droit ce tour-ci voit le résultat et peut le faire relancer (une fois par tour).
         */
        private int recordedDie(int roller) {
            int value = recordedTosses(1, 6).getFirst();
            // seuls des dés lancés avant (2e dé de Dice Jar) : la question reste possible, le rejeu relance les mêmes dés
            List<DuelEvent> since = events.subList(eventsAtStart, events.size());
            // Duel déjà modifié : la question suspend le maillon (pas de rejeu), les événements restent ; sinon rejeu depuis le début
            boolean dirty = silentMutation || onLinkThread() && linkRun.paused
                    || !since.stream().allMatch(ev -> ev instanceof DuelEvent.DiceRolled);
            boolean canAsk = onLinkThread() || answers instanceof ArrayList && !dirty;
            for (int p = 0; p < 2 && canAsk; p++) {
                if (diceRerollGranted[p] != state.turnNumber() || diceRerollUsed[p] == state.turnNumber()) continue;
                if (!dirty && answerIndex >= answers.size()) since.clear();   // question nouvelle : le script sera rejoué depuis le début
                if (chooseOption(p, "ygocraft.select.dice_reroll", List.of("ygocraft.option.dice_keep_" + value, "ygocraft.option.dice_reroll")) == 1) {
                    diceRerollUsed[p] = state.turnNumber();
                    value = recordedTosses(1, 6).getFirst();
                }
                break;
            }
            return canAsk ? changeDie(value, since) : value;
        }

        private final Set<Integer> sixUsed = new HashSet<>();      // That Six : un seul dé changé par résolution

        /** That Six : son contrôleur peut transformer le résultat (1, 3, 5 → 6 ; 2, 4, 6 → 1). */
        private int changeDie(int value, List<DuelEvent> since) {
            var kind = EffectParts.RestrictionKind.DIE_RESULT_MAY_BE_CHANGED;
            if (!anyDeclares(kind)) return value;
            for (CardInstance src : state.allCards()) {
                if (src.zone() != ZoneType.SPELL_TRAP_ZONE || !src.isFaceUp() || sixUsed.contains(src.uid) || !mayDeclare(src, kind)
                        || effectsNegated(src)) continue;
                boolean dirty = silentMutation || onLinkThread() && linkRun.paused
                        || !since.stream().allMatch(ev -> ev instanceof DuelEvent.DiceRolled);
                if (!dirty && answerIndex >= answers.size()) since.clear();
                int changed = value % 2 == 1 ? 6 : 1;
                if (chooseOption(src.controller(), "ygocraft.select.that_six",
                        List.of("ygocraft.option.dice_keep_" + value, "ygocraft.option.dice_six_" + changed)) == 1) {
                    sixUsed.add(src.uid);
                    value = changed;
                }
            }
            return value;
        }

        @Override public boolean placeFaceUp(CardInstance c) {
            int zone = state.player(controller).freeSpellTrapZone();
            if ((c.zone() != ZoneType.HAND && c.zone() != ZoneType.DECK) || c.data.isMonster() || zone < 0) return false;
            moveCard(c, ZoneType.SPELL_TRAP_ZONE, zone, controller);
            c.setFaceUp(true);
            c.setTurnPlaced(state.turnNumber());
            return true;
        }

        @Override public boolean placeInPendulumZone(CardInstance c) {
            int zone = freePendulumZone(controller);
            if (zone < 0 || !isPendulumCard(c) || necroLocked(c) && c.zone() == ZoneType.GRAVEYARD
                    || c.zone() != ZoneType.DECK && c.zone() != ZoneType.EXTRA_DECK && c.zone() != ZoneType.GRAVEYARD) return false;
            moveCard(c, ZoneType.SPELL_TRAP_ZONE, zone, controller);
            c.setFaceUp(true);
            c.setTurnPlaced(state.turnNumber());
            return true;
        }

        @Override public boolean placeAsSpell(CardInstance c) {
            int zone = state.player(c.owner).freeSpellTrapZone();
            if (!c.data.isMonster() || c.zone() == ZoneType.SPELL_TRAP_ZONE || zone < 0 || necroLocked(c)) return false;
            if (c.zone().isOnField()) onLeaveField(c);
            ZoneType from = c.zone();
            state.moveCard(c, ZoneType.SPELL_TRAP_ZONE, c.owner, zone);
            c.setFaceUp(true);
            c.setTurnPlaced(state.turnNumber());
            events.add(new DuelEvent.CardMoved(c.uid, from, ZoneType.SPELL_TRAP_ZONE));
            return true;
        }

        @Override public boolean activateFieldSpell(CardInstance c) {
            if (!canActivateFieldSpell(c)) return false;
            CardInstance old = state.player(controller).fieldZone();
            if (old != null) sendToGraveyard(old);
            moveCard(c, ZoneType.FIELD_ZONE, 0, controller);
            c.setFaceUp(true);
            c.setTurnPlaced(state.turnNumber());
            // EDOPro Duel.ActivateFieldSpell : coût et « 1 par tour » de l'activation, ni ciblage ni effet « à l'activation »
            EffectDefinition e = fieldActivation(c);
            if (e != null) {
                if (e.hardOncePerTurn()) hardOptUsed.add(hardKey(controller, c, e));
                e.cost().pay(new Ctx(c, controller, List.of()));
            }
            return true;
        }

        private EffectDefinition fieldActivation(CardInstance c) {
            for (EffectDefinition e : effectsOf(c)) if (e.type() == EffectType.CARD_ACTIVATION) return e;
            return null;
        }

        @Override public boolean canActivateFieldSpell(CardInstance c) {
            if (c.zone() != ZoneType.DECK || !c.data.isSpell() || c.data.spellType() != SpellType.FIELD || prohibited(c)
                    || nameLocked(controller, c) || cardRestrictionActive(EffectParts.RestrictionKind.NO_SPELLS)
                    || trapRuleActive(EffectParts.RestrictionKind.SPELLS_MUST_BE_SET) || monsterSetRule()
                    || restricted(c, EffectParts.RestrictionKind.CANNOT_BE_ACTIVATED)
                    || restricted(c, EffectParts.RestrictionKind.CARD_CANNOT_BE_ACTIVATED)) return false;
            EffectDefinition e = fieldActivation(c);
            return e == null || (!e.hardOncePerTurn() || !hardOptUsed.contains(hardKey(controller, c, e)))
                    && e.condition().test(new Ctx(c, controller, List.of())) && e.cost().canPay(new Ctx(c, controller, List.of()));
        }

        @Override public void reduceNextBattleDamageToZero(int player) { silentMutation = true; nextBattleDamageZero[player] = state.turnNumber(); }
        @Override public void negateFieldAndUseOriginalStatsThisBattle() {
            silentMutation = true;
            scriptureAttack = attackSerial;
            scriptureUid = source.uid;
        }

        @Override public void halveBattleDamage(int player) { silentMutation = true; halvedBattleDamage[player] = true; }

        @Override public boolean leftByTribute(CardInstance c) {
            return tributedLife.getOrDefault(c.uid, -1) == c.incarnation();
        }

        @Override public boolean tributedThisTurn(CardInstance c, boolean byEffect) {
            if (c == null) return false;                       // hôte disparu (Jeton, carte mélangée)
            Integer t = (byEffect ? effectTributedAt : tributedAt).get(c.uid);
            return t != null && t == state.turnNumber();
        }

        @Override public boolean replaceAttacker(CardInstance c) {
            if (pendingAttack == null || c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()
                    || c.controller() != state.card(pendingAttack[0]).controller()) return false;
            silentMutation = true;
            if (!c.position().isAttack()) changePosition(c, BattlePosition.FACE_UP_ATTACK);
            if (!c.position().isAttack()) return false;
            recordAttackEnd();
            c.markAttacked();
            battleAttackers.add(c.uid);
            pendingAttack[0] = c.uid;
            pendingAttack[2] = state.player(DuelState.opponentOf(c.controller())).monsters().size();   // Mutant Mindmaster : pas de rejeu
            return true;
        }

        @Override public CardInstance doomedVictimOf(CardInstance killer) {
            if (doomed.contains(killer.uid) || !lastBattle.contains(killer.uid)) return null;
            for (int uid : lastBattle)
                if (uid != killer.uid && doomed.contains(uid) && state.card(uid).controller() != killer.controller()) return state.card(uid);
            return null;
        }

        @Override public void shuffleDoomedIntoDeck(CardInstance victim) {
            if (doomed.contains(victim.uid)) doomedToDeck.add(victim.uid);
        }

        @Override public void destroyWeakerAttackerAfterBattle() {
            silentMutation = true;
            punch = source;
            punchController = controller;
        }

        @Override public boolean specialSummonToken(CardData token, int player, BattlePosition position) {
            int zone = state.player(player).freeMonsterZone();
            if (zone < 0 || summonsStopped(true) || controllerRule(player, EffectParts.RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON)   // Acid Golem
                    || floatingSpecialSummonBan(player)
                    || summonBlocked(state.detached(token, player), player)) return false;
            CardInstance c = state.createToken(token, player, zone);
            c.setPosition(position);
            c.setTurnPlaced(state.turnNumber());
            c.markSummonedThisTurn();
            events.add(new DuelEvent.Summoned(c.uid, player, SummonType.SPECIAL));
            return true;
        }

        @Override public boolean specialSummonAsTrapMonster(com.ygocraft.engine.card.MonsterData as, BattlePosition position) {
            int zone = state.player(controller).freeMonsterZone();
            if (source.zone() != ZoneType.SPELL_TRAP_ZONE || !source.isFaceUp() || zone < 0 || summonForbidden(true, controller)) return false;
            if (summonBlocked(state.detached(source.data.asTrapMonster(as), controller), controller)) return false;
            source.disguise(source.data.asTrapMonster(as));
            inDuelStamp = -1;
            moveCard(source, ZoneType.MONSTER_ZONE, zone, controller);
            source.setPosition(position);
            source.setTurnPlaced(state.turnNumber());
            source.markSummonedThisTurn();
            events.add(new DuelEvent.Summoned(source.uid, controller, SummonType.SPECIAL));
            return true;
        }

        @Override public boolean specialSummonAsNormalMonster(com.ygocraft.engine.card.MonsterData as, BattlePosition position) {
            int zone = state.player(controller).freeMonsterZone();
            CardData d = source.printedCard();
            CardData monster = new CardData(d.id(), d.name(), com.ygocraft.engine.card.CardKind.MONSTER, as, null, null, d.text(), d.art());
            if (source.zone() != ZoneType.GRAVEYARD || zone < 0 || summonForbidden(true, controller)
                    || summonBlocked(state.detached(monster, controller), controller)) return false;
            moveCard(source, ZoneType.MONSTER_ZONE, zone, controller);
            source.disguise(monster);
            inDuelStamp = -1;
            source.setFaceUp(true);
            source.setPosition(position);
            source.setTurnPlaced(state.turnNumber());
            source.markSummonedThisTurn();
            events.add(new DuelEvent.Summoned(source.uid, controller, SummonType.SPECIAL));
            return true;
        }

        @Override public boolean fusionSummonBanishing(CardInstance fusion, List<CardInstance> materials) {
            boolean support = machineFusionSupport() && fusion.data.monster().race() == com.ygocraft.engine.card.MonsterRace.MACHINE;
            if (fusion.zone() != ZoneType.EXTRA_DECK || fusion.owner != controller || prohibited(fusion) || !materialsUsable(materials, true)
                    || !chainMaterial() && !support && materials.stream().anyMatch(m -> m.zone() == ZoneType.GRAVEYARD)
                    || !com.ygocraft.engine.summon.MaterialRules.fusion(fusion.data, materials.stream().map(this::materialData).toList())) return false;
            if (!procedureSummon(fusion, moreMaterials(fusion, materials, false), SummonType.FUSION, ZoneType.BANISHED)) return false;
            if (support && !chainMaterial()) consumeMachineFusionSupport();    // avec Chain Material, le script dit lequel a servi
            return true;
        }

        @Override public void consumeMachineFusionSupport() {
            floatingRestrictions.removeIf(f -> f[1] == EffectParts.RestrictionKind.CYBERNETIC_FUSION_SUPPORT && (int) f[4] == controller);
        }

        @Override public boolean machineFusionSupport() {
            return floatingRestrictions.stream().anyMatch(f -> f[1] == EffectParts.RestrictionKind.CYBERNETIC_FUSION_SUPPORT
                    && (int) f[4] == controller && (int) f[0] >= state.turnNumber());
        }

        @Override public List<CardInstance> synchroMaterialCards(CardInstance synchro) {
            return synchroMaterials.getOrDefault(synchro.uid, List.of()).stream().map(m -> state.card(m[0])).filter(java.util.Objects::nonNull).toList();
        }

        @Override public boolean fusionSummonSendingOrBanishing(CardInstance fusion, List<CardInstance> materials) {
            if (fusion.zone() != ZoneType.EXTRA_DECK || fusion.owner != controller || prohibited(fusion) || materials.isEmpty()
                    || new HashSet<>(materials).size() != materials.size() || summonProcedureOf(fusion.data) != null) return false;
            for (CardInstance m : materials) {
                boolean own = (m.zone() == ZoneType.MONSTER_ZONE || m.zone() == ZoneType.HAND) && m.controller() == controller;
                boolean inGrave = m.zone() == ZoneType.GRAVEYARD && m.owner == controller && canBanishFromGraveyard(controller) && !noBanishing();
                if (!m.data.isMonster() || !own && !inGrave) return false;
            }
            if (!com.ygocraft.engine.summon.MaterialRules.fusion(fusion.data, materials.stream().map(this::materialData).toList())) return false;
            banishGraveMaterials = true;
            try { return procedureSummon(fusion, materials, SummonType.FUSION); } finally { banishGraveMaterials = false; }
        }
        private boolean banishGraveMaterials;

        @Override public boolean fusionSummonBanishingFromFieldOrGraveyard(CardInstance fusion, List<CardInstance> materials) {
            if (fusion.zone() != ZoneType.EXTRA_DECK || fusion.owner != controller || prohibited(fusion)
                    || materials.isEmpty() || new HashSet<>(materials).size() != materials.size()) return false;
            for (CardInstance m : materials) {
                boolean onField = m.zone() == ZoneType.MONSTER_ZONE && m.controller() == controller;
                boolean inGrave = m.zone() == ZoneType.GRAVEYARD && m.owner == controller && canBanishFromGraveyard(controller);
                if (!m.data.isMonster() || !onField && !inGrave) return false;
            }
            if (!com.ygocraft.engine.summon.MaterialRules.fusion(fusion.data, materials.stream().map(this::materialData).toList())) return false;
            return procedureSummon(fusion, moreMaterials(fusion, materials, true), SummonType.FUSION, ZoneType.BANISHED);
        }

        private EffectDefinition forcedEffect(CardInstance trap) {
            if (!trap.data.isTrap() || trap.isFaceUp() || prohibited(trap) || spellTrapsLocked()
                    || jinzoNegates(trap)) return null;
            for (EffectDefinition e : effectsOf(trap)) {
                if (e.type() != EffectType.CARD_ACTIVATION) continue;
                Ctx tctx = new Ctx(trap, trap.controller(), List.of());
                if (e.condition().test(tctx) && payable(e, tctx) && e.targeting().isSatisfiable(tctx)) return e;
            }
            return null;
        }

        @Override public boolean forceActivation(CardInstance trap) {
            EffectDefinition e = forcedEffect(trap);
            if (e == null || resolving == null) return false;
            // le contrôleur du Piège choisit cibles et coût AVANT toute modification (la résolution peut être rejouée)
            int p = trap.controller();
            Ctx as = new Ctx(trap, p, List.of());
            EffectParts.Targeting tg = e.targeting();
            List<CardInstance> targets = tg.required()
                    ? select(p, "ygocraft.select.forced_targets", tg.candidates(as), tg.min(), tg.max()) : List.of();
            if (targets.size() < tg.min() || !tg.setAllowed(as, targets)) return false;
            EffectParts.CostChoice choice = e.cost().choice(new Ctx(trap, p, targets));
            List<CardInstance> costChosen = choice == null ? List.of()
                    : select(p, choice.promptKey(), choice.candidates(), choice.min(), choice.max());
            if (choice != null && !e.cost().chosenAllowed(new Ctx(trap, p, targets), costChosen)) return false;
            silentMutation = true;
            trap.setFaceUp(true);
            faceUpClock.put(trap.uid, new int[]{trap.incarnation(), ++clock});
            // son effet se résout juste après ce maillon, sans chaîne (référence EDOPro), comme une Magie copiée
            ChainLink link = new ChainLink(resolving.number(), trap, e, p, e.speedFor(trap.data),
                    targets.stream().map(t -> t.uid).toList(), targets.stream().map(CardInstance::incarnation).toList());
            continuation = link;
            continuationCost = () -> {
                Ctx payCtx = new Ctx(trap, p, targets).activationCost();
                if (choice != null) e.cost().pay(payCtx, costChosen); else e.cost().pay(payCtx);
                costValues.put(link.number(), payCtx.costValue);
            };
            return true;
        }

        @Override public void substituteBanishedMonstersThisTurn() {
            silentMutation = true;
            substituteTurn[controller] = state.turnNumber();
        }

        @Override public List<CardInstance> banishableGraveyardMonsters(EffectParts.CardFilter filter) {
            return banishableGraveyardMonstersOf(controller, filter);
        }

        @Override public void changeLevelThisTurn(CardInstance c, int delta) {
            silentMutation = true;
            int[] set = levelThisTurn.get(c.uid);
            int base = set != null && set[0] == state.turnNumber() ? set[1] : c.data.monster().level();
            levelThisTurn.put(c.uid, new int[]{state.turnNumber(), Math.max(1, base + delta)});
        }

        @Override public void lowerLevelOnField(CardInstance c, int levels) {
            if (c.zone() != ZoneType.MONSTER_ZONE) return;
            silentMutation = true;
            int[] had = levelLoss.get(c.uid);
            levelLoss.put(c.uid, new int[]{c.incarnation(), levels + (had != null && had[0] == c.incarnation() ? had[1] : 0)});
        }

        @Override public void equippedLevelBonus(CardInstance equipCard, int levels) {
            silentMutation = true;
            equipLevels.put(equipCard.uid, new int[]{equipCard.incarnation(), levels});
        }

        @Override public void redirectDoubleDamage(ChainLink link, int player) {
            redirectDamage(link, player);
            doubledDamageLinks.add(link.number());
        }

        @Override public void lockMonsterTargetingWhileAttacking(CardInstance attacker) {
            silentMutation = true;
            targetingLocks.put(attacker.uid, new int[]{attacker.incarnation(), state.turnNumber()});
        }

        @Override public void protectBattlersThisBattle() { silentMutation = true; protectedBattle = attackSerial; }

        @Override public void afterThisDamageCalculation(EffectParts.Resolution r) {
            silentMutation = true;
            afterCalculation.add(new Object[]{attackSerial, source, controller, r});
        }

        @Override public boolean activatedOnSpecialSummon(com.ygocraft.engine.chain.ChainLink link) { return specialSummonLinks.contains(link.number()); }

        @Override public void setLevelThisTurn(CardInstance c, int level) {
            silentMutation = true;
            levelThisTurn.put(c.uid, new int[]{state.turnNumber(), level});
        }

        @Override public boolean fieldReplacesGraveyard(int player) { return substituteTurn[player] == state.turnNumber(); }

        @Override public List<CardInstance> banishableGraveyardMonstersOf(int player, EffectParts.CardFilter filter) {
            // Spirit Elimination : les monstres du Terrain remplacent ceux du Cimetière, avec la même exigence (ex. Démons pour
            // Dark Necrofear) ; un monstre face verso n'a pas de propriété connue, il ne convient que sans exigence
            if (fieldReplacesGraveyard(player))
                return state.player(player).monsters().stream().filter(m -> m != source
                        && (filter == EffectParts.CardFilter.ANY || (m.isFaceUp() && filter.test(this, m)))).toList();
            if (!canBanishFromGraveyard()) return List.of();
            return state.player(player).graveyard().stream().filter(c -> c.data.isMonster() && filter.test(this, c)).toList();
        }

        @Override public boolean isRuleActive(EffectParts.RestrictionKind kind) {
            return kind == EffectParts.RestrictionKind.NO_DECK_TO_GRAVEYARD ? cardRestrictionActive(kind) : ruleActive(kind);
        }

        @Override public boolean wasFaceUpWhenItLeftTheField(CardInstance c) { return leftFieldFaceUp.getOrDefault(c, false); }
        @Override public ZoneType zoneWhenItLeftTheField(CardInstance c) { return leftFieldZone.get(c); }

        @Override public int equipControllerWhenItLeftTheField(CardInstance c) { return leftFieldEquipped.getOrDefault(c, -1); }
        @Override public int equipsWhenItLeftTheField(CardInstance c) { return leftFieldEquips.getOrDefault(c, 0); }
        @Override public boolean hadMonsterEquipWhenItLeftTheField(CardInstance c) { return leftFieldEquippedMonsters.contains(c); }
        @Override public int equipHolderWhenItLeftTheField(CardInstance c) { return leftFieldHolder.getOrDefault(c, -1); }

        @Override public boolean isTuner(CardInstance c) {
            return c.data.isMonster() && (c.data.monster().isTuner() || restricted(c, EffectParts.RestrictionKind.TREATED_AS_TUNER)
                    || counter(c, EffectContext.TUNER_COUNTER) > 0);
        }
        @Override public boolean wasTunerWhenItLeftTheField(CardInstance c) { return leftFieldTuner.contains(c); }
        @Override public boolean wasNegatedWhenItLeftTheField(CardInstance c) { return leftFieldNegated.contains(c); }
        @Override public boolean indestructibleByBattle(CardInstance c) { return restricted(c, EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE); }
        @Override public List<CardInstance> faceUpDestroyedThisTurn() {
            return turnFaceUpDestroyed.stream().filter(d -> (int) d[1] == controller).map(d -> (CardInstance) d[0]).toList();
        }
        @Override public List<CardInstance> destroyedAndSentThisTurn() {
            return turnDestroyedToGrave.stream().filter(d -> (int) d[1] == controller)
                    .map(d -> (CardInstance) d[0]).toList();
        }
        @Override public CardInstance departed(int uid) { return DuelEngine.this.departed(uid); }
        @Override public void modifyOwnAtk(int atk) {
            CardInstance c = state.card(source.uid);
            if (c == null || c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return;
            modifyStats(c, atk, 0);
            ownAtkGains.merge(c.uid, new int[]{c.incarnation(), atk}, (a, b) -> a[0] == b[0] ? new int[]{b[0], a[1] + b[1]} : b);
        }
        @Override public boolean lostMonsterByDestructionThisTurn() { return monsterDestroyedTurn[controller] == state.turnNumber(); }
        @Override public boolean leftTheFieldEquipped(CardInstance c) { return leftFieldEquipped.containsKey(c) && !leftFieldLostTarget.contains(c); }
        @Override public int atkWhenItLeftTheField(CardInstance c) { return leftFieldAtk.getOrDefault(c, 0); }

        @Override public int controllerWhenItLeftTheField(CardInstance c) { return leftFieldController.getOrDefault(c, c.owner); }

        @Override public boolean destroyedOnFieldThisTurn(CardInstance c) {
            int[] d = turnDestroyed.get(c.uid);
            return d != null && d[0] == c.incarnation() && d[1] == state.turnNumber() && c.zone() == ZoneType.GRAVEYARD;
        }

        @Override public int destroyedOnFieldTurn(CardInstance c) {
            int[] d = turnDestroyed.get(c.uid);
            return d != null && d[0] == c.incarnation() && c.zone() == ZoneType.GRAVEYARD ? d[1] : -1;
        }

        @Override public boolean usedOncePerDuel(String key) { return oncePerDuel.contains(controller + ":" + key); }

        @Override public void markUsedOncePerDuel(String key) { silentMutation = true; oncePerDuel.add(controller + ":" + key); }

        @Override public void atEndPhaseTrigger(int turnNumber, String... effectKeys) {
            silentMutation = true;
            endPhaseTriggers.add(new Object[]{turnNumber, source, effectKeys, controller});
        }

        @Override public void atNextDrawPhase(int drawPlayer, String effectKey) {
            silentMutation = true;
            drawPhaseEffects.add(new Object[]{drawPlayer, state.turnNumber(), source, effectKey, controller});
        }

        @Override public List<DuelEvent> triggerEvents() { return happening != null ? happening : recentEvents; }

        @Override public void watchEvents(int lastTurn, java.util.function.BiPredicate<EffectContext, DuelEvent> onEvent) {
            silentMutation = true;
            eventWatches.add(new Object[]{lastTurn, source, controller, onEvent});
        }

        @Override public void applyOutsideChain(EffectParts.Resolution r) {
            silentMutation = true;
            laterEffects.add(new Object[]{source, controller, r});
        }

        @Override public void watchAdditions(int player, EffectParts.Resolution then) {
            silentMutation = true;
            additionSeen[player] = false;                 // ce qui a été ajouté avant ne compte pas
            additionWatchers.add(new Object[]{player, state.turnNumber(), source, then, controller});
        }

        @Override public void watchDraws(int player, int lastTurn, java.util.function.BiConsumer<EffectContext, CardInstance> onDraw) {
            silentMutation = true;
            drawWatchers.add(new Object[]{player, lastTurn, source, onDraw, controller});
        }

        @Override public void beforeNextDraw(int drawPlayer, EffectParts.Resolution r) {
            silentMutation = true;
            drawPhaseEffects.add(new Object[]{drawPlayer, state.turnNumber(), source, r, controller});
        }

        @Override public CardInstance procedureMaterial(CardInstance c) {
            int[] l = procedureLinks.get(c.uid);
            if (l == null) return null;
            CardInstance m = state.card(l[0]);
            return m != null && m.incarnation() == l[1] ? m : null;
        }

        @Override public boolean normalSummonedOrFlippedThisTurn(CardInstance c) {
            int[] f = turnFlips.get(c.uid);
            if (f != null && f[0] == c.incarnation() && f[1] == state.turnNumber()) return true;
            int[] s = turnSummons.get(c.uid);
            return s != null && s[0] == c.incarnation() && s[1] == state.turnNumber() && s[2] == 0;
        }

        @Override public boolean tributedForSummonOf(CardInstance tributed, CardInstance summoned) {
            int[] t = tributedFor.get(tributed.uid);
            return t != null && t[0] == tributed.incarnation() && t[1] == summoned.uid;
        }

        @Override public int tributedLevel(CardInstance tributed) {
            int[] t = tributedFor.get(tributed.uid);
            if (t != null && t.length > 3 && t[0] == tributed.incarnation()) return t[3];
            return tributed.data.isMonster() ? tributed.data.monster().level() : 0;
        }

        @Override public int tributedForSummonTurn(CardInstance tributed) {
            int[] t = tributedFor.get(tributed.uid);
            return t != null && t.length > 4 && t[0] == tributed.incarnation() ? t[4] : -1;
        }

        @Override public boolean specialSummonedFromExtraDeckThisTurn(int player) {
            return specialSummonOrigins.stream().anyMatch(s -> s[0] == state.turnNumber() && s[1] == player && s[3] == 0);
        }

        @Override public boolean specialSummonedFromExtraThisTurn(int player, java.util.function.Predicate<CardInstance> except) {
            return specialSummonOrigins.stream().anyMatch(s -> s[0] == state.turnNumber() && s[1] == player && s[3] == 0
                    && (state.card(s[2]) == null || !except.test(state.card(s[2]))));
        }

        @Override public boolean leftFromPendulumZone(CardInstance c) { return leftFieldScale.contains(c); }
        @Override public BattlePosition positionWhenItLeft(CardInstance c) { return leftFieldPosition.get(c); }
        @Override public int levelWhenItLeft(CardInstance c) { return leftFieldLevel.getOrDefault(c, 0); }

        @Override public boolean specialSummonBlocked(CardInstance c) { return summonBlocked(c, controller); }

        @Override public boolean fusionSummonFromDeck(CardInstance fusion, List<CardInstance> materials) {
            if (fusion.zone() != ZoneType.EXTRA_DECK || fusion.owner != controller || prohibited(fusion) || noPolymerization(fusion)
                    || materials.isEmpty() || new HashSet<>(materials).size() != materials.size()
                    || materials.stream().anyMatch(m -> m.zone() != ZoneType.DECK || m.owner != controller)
                    || !com.ygocraft.engine.summon.MaterialRules.fusion(fusion.data, materials.stream().map(this::materialData).toList())) return false;
            return procedureSummon(fusion, materials, SummonType.FUSION);
        }

        @Override public com.ygocraft.engine.card.Attribute tributedAttribute(CardInstance tributed) {
            int[] t = tributedFor.get(tributed.uid);
            if (t != null && t.length > 2 && t[2] >= 0 && t[0] == tributed.incarnation()) return com.ygocraft.engine.card.Attribute.values()[t[2]];
            return tributed.data.isMonster() ? tributed.data.monster().attribute() : null;
        }

        @Override public List<CardInstance> tributesOf(CardInstance summoned) {
            List<CardInstance> out = new ArrayList<>();
            for (Map.Entry<Integer, int[]> e : tributedFor.entrySet()) {
                CardInstance t = state.card(e.getKey());
                if (t != null && e.getValue()[1] == summoned.uid && e.getValue()[0] == t.incarnation()) out.add(t);
            }
            out.sort(java.util.Comparator.comparingInt(c -> c.uid));
            return out;
        }

        @Override public boolean canSendDeckToGraveyard(int count) {
            var deck = state.player(controller).deck();
            if (deck.size() < count || cardRestrictionActive(EffectParts.RestrictionKind.NO_DECK_TO_GRAVEYARD)) return false;
            if (count == 1 && cardRestrictionActive(EffectParts.RestrictionKind.DECKS_TURNED_OVER)) return canReachGraveyard(deck.getFirst());
            // tout le Deck et tous ses monstres : la réponse ne dit rien de l'ordre du Deck, et Dimensional Fissure compte
            // même si le Deck ne contient plus de monstre
            return java.util.stream.Stream.concat(deck.stream(), state.allCards().stream().filter(c -> c.owner == controller && c.data.isMonster()))
                    .allMatch(this::canReachGraveyard);
        }

        @Override public boolean sentToGraveyardThisTurn(CardInstance c) { return sentToGraveyardOnTurn(c, state.turnNumber()); }

        @Override public boolean sentToGraveyardLastTurn(CardInstance c) { return sentToGraveyardOnTurn(c, state.turnNumber() - 1); }

        private boolean sentToGraveyardOnTurn(CardInstance c, int turn) {
            for (int[] g : new int[][]{turnOtherGraves.get(c.uid), turnMonsterGraves.get(c.uid)})
                if (g != null && g[0] == c.incarnation() && g[1] == turn && c.zone() == ZoneType.GRAVEYARD) return true;
            return false;
        }

        @Override public int turnedFaceDownBy(CardInstance c) {
            int[] h = hiders.get(c.uid);
            return h != null && h[0] == c.incarnation() && !c.isFaceUp() ? h[1] : -1;
        }

        @Override public void turnFaceUpInDeck(CardInstance c) {
            if (c.zone() != ZoneType.DECK) return;
            silentMutation = true;
            c.setFaceUp(true);
        }

        @Override public int destroyedBy(CardInstance c) {
            int[] d = destroyers.get(c.uid);
            return d != null && d[0] == c.incarnation() ? d[1] : controllerWhenItLeftTheField(c);
        }

        @Override public boolean ownMonsterSentToGraveyardThisTurn() {
            return turnMonsterGraves.entrySet().stream().anyMatch(en -> en.getValue()[1] == state.turnNumber() && en.getValue()[2] == controller
                    && en.getValue()[3] == controller);           // propriétaire retenu : la carte a pu retourner au Deck (nouvel uid)
        }

        @Override public List<CardInstance> monstersSentToGraveyardThisTurn(int player) {
            List<CardInstance> out = new ArrayList<>();
            for (Map.Entry<Integer, int[]> en : turnMonsterGraves.entrySet()) {
                CardInstance c = state.card(en.getKey());
                if (c != null && c.zone() == ZoneType.GRAVEYARD && c.incarnation() == en.getValue()[0]
                        && en.getValue()[1] == state.turnNumber() && en.getValue()[2] == player) out.add(c);
            }
            out.sort(java.util.Comparator.comparingInt(c -> c.uid));
            return out;
        }

        @Override public int tributeSummonMaterialsThisTurn() { return tributeSummonMaterials[controller]; }
        @Override public int tributedForSummonThisTurn(java.util.function.Predicate<CardData> filter) {
            return (int) tributedForSummon.get(controller).stream().filter(filter).count();
        }
        @Override public int synchroNonTunerKinds(CardInstance c) {
            return Integer.valueOf(c.incarnation()).equals(synchroSummoned.get(c.uid)) ? synchroKinds.getOrDefault(c.uid, 0) : 0;
        }
        @Override public void unaffectedByOtherCardsThisTurn(CardInstance c) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            phaseShields.put(c.uid, new Object[]{c.incarnation(), state.turnNumber(), null, source});
        }
        @Override public void markProperlySummoned(CardInstance c) { c.markProperlySummoned(); }

        @Override public boolean wasNormalSummonedOrSet(CardInstance c) {
            return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.data.isMonster() && !c.isToken()
                    && !Integer.valueOf(c.incarnation()).equals(specialIncarnations.get(c.uid));
        }

        @Override public void sendToGraveyardByRule(CardInstance c) {
            if (c.zone() == ZoneType.HAND || c.zone().isOnField() && c.zone() != ZoneType.OVERLAY) moveCard(c, ZoneType.GRAVEYARD, -1);
        }

        @Override public boolean wasTributeSummoned(CardInstance c) {
            return c != null && c.zone() == ZoneType.MONSTER_ZONE && cardCounter(c, TRIBUTE_SUMMONED_KEY) == 1;
        }

        @Override public void skipNormalDraw() { silentMutation = true; normalDrawPending = false; }

        @Override public boolean normalDrawPending() { return normalDrawPending; }

        @Override public void atNextEndPhase(EffectParts.Resolution r) {
            silentMutation = true;
            int turn = state.phase() == Phase.END ? state.turnNumber() + 1 : state.turnNumber();
            phaseHooks.add(new Object[]{turn, "end_phase", source, controller, deferred(r)});
        }

        @Override public void atEndOfTurn(int turnNumber, EffectParts.Resolution r) {
            silentMutation = true;
            phaseHooks.add(new Object[]{turnNumber, "turn_end", source, controller, deferred(r)});
        }

        @Override public boolean returnToField(CardInstance c, int player, BattlePosition position) {
            if (c.zone() != ZoneType.BANISHED || !c.data.isMonster()) return false;   // Piège-Monstre banni : redevenu Piège
            int zone = state.player(player).freeMonsterZone();
            if (zone < 0) { moveCard(c, ZoneType.GRAVEYARD, -1); return false; }     // pas de zone : au Cimetière
            moveCard(c, ZoneType.MONSTER_ZONE, zone, player);
            c.setPosition(!position.isFaceUp() && faceDownForbidden() ? BattlePosition.FACE_UP_DEFENSE : position);
            c.setTurnPlaced(state.turnNumber());
            return true;
        }

        @Override public boolean returnToZone(CardInstance c, int player, int zone, BattlePosition position) {
            if (c.zone() != ZoneType.BANISHED || !c.data.isMonster() || state.player(player).monsterZone(zone) != null) return false;
            moveCard(c, ZoneType.MONSTER_ZONE, zone, player);
            c.setPosition(!position.isFaceUp() && faceDownForbidden() ? BattlePosition.FACE_UP_DEFENSE : position);
            c.setTurnPlaced(state.turnNumber());
            return true;
        }

        @Override public void decideDuel(int winner, String reason) {
            if (!state.isOver()) state.endDuel(winner, reason);
        }

        @Override public void forcedBattle(CardInstance atk, CardInstance def) {
            if (atk.zone() != ZoneType.MONSTER_ZONE || def.zone() != ZoneType.MONSTER_ZONE || !atk.position().isAttack()
                    || atk.controller() == def.controller()) return;
            int a = effectiveAtk(atk), d = def.position().isAttack() ? effectiveAtk(def) : effectiveDef(def);
            if (a > d && def.position().isAttack()) battleDamage(def.controller(), a - d, atk.uid);
            else if (a < d) battleDamage(atk.controller(), d - a, def.uid);
            battleWithoutDamage(atk, def);
        }

        @Override public void battleWithoutDamage(CardInstance atk, CardInstance def) {
            if (atk.zone() != ZoneType.MONSTER_ZONE || def.zone() != ZoneType.MONSTER_ZONE || !atk.position().isAttack()
                    || atk.controller() == def.controller()) return;
            events.add(new DuelEvent.AttackDeclared(atk.uid, def.uid));
            atk.markAttacked();
            fight(atk, def);
        }

        @Override public boolean calculateBattle(CardInstance atk, CardInstance def) {
            if (atk.zone() != ZoneType.MONSTER_ZONE || def.zone() != ZoneType.MONSTER_ZONE || !atk.position().isAttack()
                    || atk.controller() == def.controller()) return false;
            silentMutation = true;
            int a = effectiveAtk(atk), d = def.position().isAttack() ? effectiveAtk(def) : effectiveDef(def);
            if (a > d && def.position().isAttack()) battleDamage(def.controller(), a - d, atk.uid);
            else if (a < d) battleDamage(atk.controller(), d - a, def.uid);
            fight(atk, def);
            return true;
        }

        /** Retournement, mémoire du combat et destructions, sans les dommages ni la déclaration. */
        private void fight(CardInstance atk, CardInstance def) {
            turnBattlers.put(atk.uid, new int[]{atk.incarnation(), state.turnNumber()});
            turnBattlers.put(def.uid, new int[]{def.incarnation(), state.turnNumber()});
            phaseBattlers.put(atk.uid, atk.incarnation());
            phaseBattlers.put(def.uid, def.incarnation());
            if (def.position() == BattlePosition.FACE_DOWN_DEFENSE) changePosition(def, BattlePosition.FACE_UP_DEFENSE);   // FLIP
            List<CardInstance> destroyed = new ArrayList<>();
            int a = effectiveAtk(atk);
            if (def.position().isAttack()) {
                int d = effectiveAtk(def);
                if (a > d) destroyed.add(def);
                else if (a < d) destroyed.add(atk);
                else if (a > 0) { destroyed.add(atk); destroyed.add(def); }
            } else if (a > effectiveDef(def)) destroyed.add(def);
            destroyed.removeIf(DuelEngine.this::survivesBattle);
            for (CardInstance c : destroyed) {
                events.add(new DuelEvent.CardDestroyed(c.uid, true));
                BattlePosition died = c.position();
                moveCard(c, ZoneType.GRAVEYARD, -1);
                if (c.zone() == ZoneType.GRAVEYARD && died != null) battleGraves.put(c.uid, new int[]{c.incarnation(), died.ordinal()});
                CardInstance killer = c == atk ? def : atk;
                battleKills.computeIfAbsent(killer.uid, k -> new ArrayList<>()).add(c.uid);
                runBattleDestructionWatches(c);
            }
        }

        @Override public void preventEffectDamageThisTurn(int player) {
            silentMutation = true;
            floatingRestrictions.add(new Object[]{state.turnNumber(), EffectParts.RestrictionKind.CONTROLLER_TAKES_NO_EFFECT_DAMAGE,
                    (EffectParts.CardFilter) (c2, c) -> true, source, player});
        }

        @Override public void restrictThisTurn(EffectParts.RestrictionKind kind, EffectParts.CardFilter affected) {
            restrictUntilEndOfTurn(kind, affected, state.turnNumber());
        }

        @Override public void restrictUntilEndOfTurn(EffectParts.RestrictionKind kind, EffectParts.CardFilter affected, int lastTurn) {
            silentMutation = true;
            Set<Long> immune = targetImmune();
            EffectParts.CardFilter f = immune.isEmpty() ? affected : (x, c) -> !immune.contains(lifeKey(c)) && affected.test(x, c);
            floatingRestrictions.add(new Object[]{Math.max(lastTurn, state.turnNumber()), kind, f, source, controller});
        }

        @Override public void preventBattleDamageThisTurn(int player) {
            silentMutation = true;
            EffectParts.CardFilter all = (c2, c) -> true;
            floatingRestrictions.add(new Object[]{state.turnNumber(), EffectParts.RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, all, source, player});
        }

        @Override public void preventAllDamageTo(int player, int lastTurn) {
            silentMutation = true;
            EffectParts.CardFilter all = (c2, c) -> true;
            floatingRestrictions.add(new Object[]{lastTurn, EffectParts.RestrictionKind.CONTROLLER_TAKES_NO_DAMAGE_FROM, all, source, player});
        }

        @Override public void allowTrapFromHandThisTurn() {
            silentMutation = true;
            trapFromHandTurn[controller] = state.turnNumber();
        }

        @Override public void setHandLimit(int player, int limit) {
            silentMutation = true;
            handLimit[player] = limit;
        }

        @Override public void setLifePoints(int player, int value) {
            int old = state.player(player).lifePoints();
            state.setLifePoints(player, value);
            events.add(new DuelEvent.LifePointsChanged(player, old, value));
        }

        @Override public void exchangeLifePoints() {
            int a = state.player(0).lifePoints(), b = state.player(1).lifePoints();
            state.setLifePoints(0, b);
            state.setLifePoints(1, a);
            events.add(new DuelEvent.LifePointsChanged(0, a, b));
            events.add(new DuelEvent.LifePointsChanged(1, b, a));
        }

        /**
         * Necrovalley : un effet ne peut pas déplacer une carte du Cimetière (ni la bannir, ni la cibler). Les coûts ne
         * sont pas des effets, sauf le bannissement (une carte du Cimetière ne peut pas être bannie du tout).
         */
        private boolean necroLocked(CardInstance c) {
            return !paying && c.zone() == ZoneType.GRAVEYARD && necrovalleyAppliesTo(c) && !necroImmune();
        }

        /** Rite of Spirit : l'activation et l'effet de la carte source ne sont pas affectés par Necrovalley. */
        private boolean necroImmune() {
            return source != null && hasOwnRule(source, EffectParts.RestrictionKind.UNAFFECTED_BY_NECROVALLEY);
        }

        @Override public boolean graveyardLocked() { return ruleActive(EffectParts.RestrictionKind.NECROVALLEY); }

        @Override public boolean canBeNormalSummonedOrSet(CardInstance c) {
            return c.data.isMonster() && !c.data.isExtraDeck() && c.data.monster().frame() != com.ygocraft.engine.card.MonsterFrame.RITUAL
                    && !cannotNormalSummon(c.data);
        }

        @Override public void banNormalSummons(int player, int firstTurn, int lastTurn, boolean alsoSet, boolean alsoFlip) {
            silentMutation = true;
            summonBans.add(new int[]{player, firstTurn, lastTurn, alsoSet ? 1 : 0, alsoFlip ? 1 : 0});
        }

        @Override public boolean leftByOwnRule(CardInstance c) {
            return Integer.valueOf(c.incarnation()).equals(selfDestroyedAs.get(c.uid));
        }

        @Override public boolean destroyedByOwnRuleThisTurn(CardInstance c) {
            Integer t = selfDestroyed.get(c.uid);
            return t != null && t == state.turnNumber() && c.zone() == ZoneType.GRAVEYARD;
        }

        @Override public void sendTopOfDeckToGraveyard(int player, int count) {
            for (int i = 0; i < count && !state.player(player).deck().isEmpty(); i++) {
                CardInstance top = state.player(player).deck().getFirst();
                moveCard(top, graveOrBanish(top), -1);
                if (top.zone() == ZoneType.GRAVEYARD) { deckSent(top); events.add(new DuelEvent.SentByEffect(top.uid, ZoneType.DECK, controller)); }
            }
        }

        @Override public int expectedBattleDamage(int player) { return predictedBattleDamage()[player]; }

        @Override public int lifePointsPaidDuringLastTurn(int player) { return lpPaidLastOwnTurn[player]; }

        @Override public MonsterRace race(CardInstance c) { return raceOf(c); }

        @Override public void declareType(MonsterRace race) {
            setCardCounter(source, "shown_type", race.ordinal() + 1);
            typeStamps.put(source.uid, new int[]{source.incarnation(), ++clock});
        }

        @Override public MonsterRace declaredType(CardInstance c) {
            int n = cardCounter(c, "shown_type");
            return n <= 0 ? null : MonsterRace.values()[n - 1];
        }

        @Override public List<CardData> allCardNames() { return cards.all(); }

        @Override public boolean attackedWhileFaceUp(CardInstance monster, CardInstance card) {
            if (pendingAttack != null && pendingAttack[0] == monster.uid) return true;
            int[] end = attackEndClock.get(monster.uid), up = faceUpClock.get(card.uid);
            if (end == null || end[0] != monster.incarnation()) return false;
            return up == null || up[0] != card.incarnation() || end[1] > up[1];
        }

        @Override public List<Integer> freeMonsterZoneCodes() {
            List<Integer> out = new ArrayList<>();
            for (int p = 0; p < 2; p++)
                for (int i = 0; i < PlayerState.MONSTER_ZONES; i++) if (state.player(p).monsterZoneUsable(i)) out.add(5 * p + i);
            return out;
        }

        @Override public List<Integer> unusedSpellTrapZoneCodes() {
            List<Integer> out = new ArrayList<>();
            for (int p = 0; p < 2; p++)
                for (int i = 0; i < PlayerState.SPELL_TRAP_ZONES; i++) if (state.player(p).spellTrapZoneUsable(i)) out.add(10 + 5 * p + i);
            return out;
        }

        @Override public void blockMonsterZones(CardInstance card, List<Integer> codes) {
            silentMutation = true;
            int mask = 0;
            for (int code : codes) mask |= 1 << code;
            zoneBlocks.add(new Object[]{card, card.incarnation(), mask});
            refreshBlockedZones();
        }

        @Override public void blockMonsterZonesWhile(CardInstance card, List<Integer> codes, java.util.function.Predicate<DuelState> while_) {
            silentMutation = true;
            int mask = 0;
            for (int code : codes) mask |= 1 << code;
            conditionalBlocks.add(new Object[]{card, mask, while_});
            refreshBlockedZones();
        }

        @Override public void banishUntilStandbyInAttack(CardInstance c, int player) {
            if (c.zone() != ZoneType.MONSTER_ZONE) return;
            int was = c.controller();
            banish(c);
            if (c.zone() == ZoneType.BANISHED && !c.isToken())
                fieldReturns.add(new Object[]{c, c.incarnation(), player, -1, BattlePosition.FACE_UP_ATTACK, was, state.turnNumber()});
        }

        @Override public void banishUntilNextStandby(CardInstance c, int player) {
            if (c.zone() != ZoneType.MONSTER_ZONE || shielded(c) || restricted(c, EffectParts.RestrictionKind.CANNOT_BE_BANISHED) || !c.isToken() && banishForbidden(controller)) return;
            if (c.isToken()) { moveCard(c, ZoneType.BANISHED, -1); return; }       // un Jeton ne revient pas
            int seq = c.sequence(), was = c.controller();
            BattlePosition pos = c.position();
            moveCard(c, ZoneType.BANISHED, -1);
            if (c.zone() != ZoneType.BANISHED) return;
            fieldReturns.add(new Object[]{c, c.incarnation(), player, seq, pos, was, state.turnNumber()});
            if (seq < PlayerState.MONSTER_ZONES) blockMonsterZones(c, List.of(5 * was + seq));
        }

        @Override public void banishUntilOpponentEndPhase(CardInstance c, int endPhases) {
            if (c.zone() != ZoneType.MONSTER_ZONE || shielded(c) || restricted(c, EffectParts.RestrictionKind.CANNOT_BE_BANISHED)
                    || !c.isToken() && banishForbidden(controller)) return;
            int was = c.controller();
            BattlePosition pos = c.position();
            boolean token = c.isToken();
            moveCard(c, ZoneType.BANISHED, -1);
            if (!token && c.zone() == ZoneType.BANISHED) endPhaseReturns.add(new Object[]{c, c.incarnation(), 1 - controller, endPhases, pos, was});
        }

        @Override public void banishUntilNextStandbyFreeingZone(CardInstance c, int player) {
            int before = fieldReturns.size();
            banishUntilNextStandby(c, player);
            if (fieldReturns.size() == before) return;
            fieldReturns.get(before)[3] = -1;
            zoneBlocks.removeIf(b -> b[0] == c);
            refreshBlockedZones();
        }

        @Override public boolean drawnByEffect(DuelEvent.CardDrawn e) { return effectDraws.contains(e); }
        @Override public com.ygocraft.engine.card.CardData sentAsCostBy(CardInstance c) {
            Object[] v = costSenders.get(c.uid);
            return v != null && (int) v[0] == c.incarnation() && c.zone() == ZoneType.GRAVEYARD ? (com.ygocraft.engine.card.CardData) v[1] : null;
        }
        @Override public boolean sentForMonsterEffectThisTurn(CardInstance c) {
            Object[] v = costSenders.get(c.uid);
            return sentAsCostBy(c) != null && (int) v[2] == state.turnNumber() && ((com.ygocraft.engine.card.CardData) v[1]).isMonster();
        }
        /** Coût d'activation de {@code source} : retient la carte arrivée au Cimetière. */
        private void costSent(CardInstance c) {
            if (activationCost && c.zone() == ZoneType.GRAVEYARD) costSenders.put(c.uid, new Object[]{c.incarnation(), source.data, state.turnNumber()});
        }
        private boolean activationCost;
        Ctx activationCost() { activationCost = true; return paying(); }

        @Override public com.ygocraft.engine.card.CardData sentToGraveyardBy(CardInstance c) {
            Object[] v = graveSenders.get(c.uid);
            return v != null && (int) v[0] == c.incarnation() && c.zone() == ZoneType.GRAVEYARD ? (com.ygocraft.engine.card.CardData) v[1] : null;
        }
        @Override public com.ygocraft.engine.card.CardData sentFromHandBy(CardInstance c) {
            Object[] v = handSenders.get(c.uid);
            return v != null && (int) v[0] == c.incarnation() && c.zone() == ZoneType.GRAVEYARD ? (com.ygocraft.engine.card.CardData) v[1] : null;
        }
        @Override public int cardsDrawnByEffectThisTurn(int player) {
            return effectDrawTurn[player] == state.turnNumber() ? effectDrawCount[player] : 0;
        }

        @Override public boolean normalOrFlipSummonedThisTurn(CardInstance c) {
            int[] s = turnSummons.get(c.uid);
            return s != null && s[0] == c.incarnation() && s[1] == state.turnNumber() && s[2] == 0;
        }

        @Override public boolean atStartOfMainPhase1() { return state.phase() == Phase.MAIN1 && mainPhase1Untouched; }

        @Override public void lockSpellTrapsUntilNextTurnOf(int player) {
            silentMutation = true;
            spellTrapLockPlayer = player;
            spellTrapLockTurn = state.turnNumber();
        }

        @Override public boolean canRetargetAttack(CardInstance newTarget) {
            if (pendingAttack == null || newTarget == null || newTarget.zone() != ZoneType.MONSTER_ZONE || newTarget.uid == pendingAttack[1]) return false;
            CardInstance atk = state.card(pendingAttack[0]);
            return newTarget.controller() != atk.controller()
                    && !restricted(newTarget, EffectParts.RestrictionKind.CANNOT_BE_ATTACKED)
                    && !restricted(newTarget, EffectParts.RestrictionKind.CANNOT_BE_ATTACK_TARGET) && !guardedAgainst(newTarget.uid, atk);
        }

        @Override public boolean retargetAttack(CardInstance newTarget) {
            if (!canRetargetAttack(newTarget)) return false;
            silentMutation = true;
            pendingAttack[1] = newTarget.uid;
            events.add(new DuelEvent.AttackRedirected(pendingAttack[0], newTarget.uid));
            // la cible est imposée : pas de rejeu parce que l'effet a lui-même déplacé des monstres (Magical Arm Shield)
            pendingAttack[2] = state.player(DuelState.opponentOf(state.card(pendingAttack[0]).controller())).monsters().size();
            return true;
        }

        @Override public void proceedToDamageCalculation() {
            silentMutation = true;
            straightAttack = attackSerial;
        }

        @Override public void sealAttack() {
            silentMutation = true;
            sealedAttack = attackSerial;
        }

        @Override public boolean retargetAttackToOwn(CardInstance newTarget) {
            if (pendingAttack == null || newTarget == null || newTarget.zone() != ZoneType.MONSTER_ZONE
                    || newTarget.uid == pendingAttack[0] || newTarget.controller() != state.card(pendingAttack[0]).controller()) return false;
            silentMutation = true;
            if (!newTarget.isFaceUp()) changePosition(newTarget, BattlePosition.FACE_UP_DEFENSE);
            pendingAttack = new int[]{pendingAttack[0], newTarget.uid, pendingAttack[2]};
            events.add(new DuelEvent.AttackRedirected(pendingAttack[0], newTarget.uid));
            return true;
        }

        @Override public boolean mayAttackDirectly(CardInstance c) {
            return !restricted(c, EffectParts.RestrictionKind.CANNOT_ATTACK_DIRECTLY);
        }

        @Override public boolean makeAttackDirect() {
            if (pendingAttack == null || pendingAttack[1] == Action.DeclareAttack.DIRECT) return false;
            silentMutation = true;
            pendingAttack[1] = Action.DeclareAttack.DIRECT;
            events.add(new DuelEvent.AttackRedirected(pendingAttack[0], Action.DeclareAttack.DIRECT));
            return true;
        }

        @Override public boolean canReachGraveyard(CardInstance c) {
            if (noBanishing() && !c.isToken()) return true;                         // Imperial Iron Wall
            return !restricted(c, EffectParts.RestrictionKind.BANISH_INSTEAD) && !banishedIfItLeaves(c, ZoneType.GRAVEYARD);
        }
        @Override public boolean canBeTributed(CardInstance c) { return tributesAllowed() && !cannotBeTributed(c, false); }


        @Override public void tribute(CardInstance c) {
            if (!tributesAllowed() || cannotBeTributed(c, false)) return;
            recordTribute(c, controller);
            effectTributedAt.put(c.uid, state.turnNumber());
            if (activationCost) events.add(new DuelEvent.TributedForCost(c.uid, c.controller(), source.uid));
            else events.add(new DuelEvent.TributedByEffect(c.uid));
            moveCard(c, ZoneType.GRAVEYARD, -1);
            costSent(c);
        }

        @Override public void banishWhenItLeaves(CardInstance m) { silentMutation = true; banishOnLeave.put(m.uid, m.incarnation()); }
        @Override public void deckBottomWhenItLeaves(CardInstance m) { silentMutation = true; deckBottomOnLeave.put(m.uid, m.incarnation()); }
        @Override public void banishWhenDestroyed(CardInstance m) { silentMutation = true; banishOnDestroy.put(m.uid, m.incarnation()); }
        @Override public void lendSynchroMaterial(CardInstance m) {
            silentMutation = true;
            lentMaterials.put(m.uid, new int[]{m.incarnation(), state.turnNumber(), controller});
        }
        @Override public int destroyerKind(int uid) { return destroyerKinds.getOrDefault(uid, -1); }

        @Override public void lockEffectDrawsThisTurn() { silentMutation = true; effectDrawLockTurn[controller] = state.turnNumber(); }

        @Override public boolean effectDrawsLocked(int p) { return DuelEngine.this.effectDrawsBlocked(p); }

        @Override public void lockDeckToHandThisTurn() { silentMutation = true; deckToHandLockTurn = state.turnNumber(); }
        @Override public void guardFromBattle(CardInstance c, int penalty) {
            silentMutation = true;
            synchroGuards.put(c.uid, new int[]{c.incarnation(), -1, penalty});
        }
        @Override public void restrictXyzMaterialTo(CardInstance m, com.ygocraft.engine.card.Attribute xyzAttribute) {
            silentMutation = true;
            java.util.function.Predicate<com.ygocraft.engine.card.CardData> only = x -> x.monster().attribute() == xyzAttribute;
            xyzOnlyFor.put(m.uid, new Object[]{m.incarnation(), only});
        }
        @Override public void restrictXyzMaterialToRaces(CardInstance m, java.util.Set<com.ygocraft.engine.card.MonsterRace> races) {
            silentMutation = true;
            java.util.function.Predicate<com.ygocraft.engine.card.CardData> only = x -> races.contains(x.monster().race());
            xyzOnlyFor.put(m.uid, new Object[]{m.incarnation(), only});
        }
        @Override public int turnBanished(CardInstance c) {
            int[] v = banishTurns.get(c.uid);
            return v != null && c.zone() == ZoneType.BANISHED && v[0] == c.incarnation() ? v[1] : -1;
        }

        @Override public boolean nonXyzSpecialSummonedThisTurn(int player) { return nonXyzSummonTurn[player] == state.turnNumber(); }

        @Override public void forbidSynchroMaterial(CardInstance m) { silentMutation = true; noSynchroMaterial.put(m.uid, m.incarnation()); }
        @Override public void requireOtherSynchroMaterials(CardInstance c, String archetype) {
            silentMutation = true;
            synchroOthersMustBe.put(c.uid, new Object[]{c.incarnation(), archetype});
        }

        @Override public void restrictSynchroMaterialTo(CardInstance m, String archetype) {
            silentMutation = true;
            synchroOnlyFor.put(m.uid, new Object[]{m.incarnation(), archetype});
        }
        @Override public void forbidSynchroSummonThisTurn(int p) { silentMutation = true; noSynchroTurn[p] = state.turnNumber(); }
        @Override public boolean synchroSummonedThisTurn(int p) { return synchroDoneTurn[p] == state.turnNumber(); }

        @Override public int sentFromFieldByEffect(CardInstance c) {
            int[] s = sentFromFieldByEffect.get(c.uid);
            return s != null && s[0] == c.incarnation() && c.zone() == ZoneType.GRAVEYARD ? s[2] : -1;
        }

        @Override public void sendToGraveyard(CardInstance c) {
            if (shielded(c)) return;
            if (activationCost && Integer.valueOf(source.uid).equals(c.equippedToUid())            // Xyz Unit : « detach » prêté
                    && c.data.text().contains("as 1 of the Xyz Materials")) detachingCost = true;
            ZoneType from = c.zone();
            moveCard(c, graveOrBanish(c), -1);
            costSent(c);
            // envoyée du Terrain au Cimetière (sans destruction) par cet effet : compte pour Fairy Guardian
            if (from.isOnField() && !paying && c.zone() == ZoneType.GRAVEYARD)
                sentFromFieldByEffect.put(c.uid, new int[]{c.incarnation(), state.turnNumber(), controller});
            // (depuis la main : seule une DÉFAUSSE compte pour Electric Snake, Minar… → discard)
            if (from == ZoneType.DECK && !paying) { deckSent(c); events.add(new DuelEvent.SentByEffect(c.uid, from, controller)); }
        }
        @Override public void banish(CardInstance c) {
            if (c.zone() == ZoneType.GRAVEYARD && !canBanishFromGraveyard()) return;       // Kycoo
            if (!paying && restricted(c, EffectParts.RestrictionKind.CANNOT_BE_BANISHED)) return;   // Miracle Jurassic Egg
            if (!shielded(c) && !(banishForbidden(controller) && !c.isToken())) moveCard(c, ZoneType.BANISHED, -1);
            if (!paying && c.zone() == ZoneType.BANISHED) banishedBy.put(c.uid, new int[]{c.incarnation(), controller});
        }
        @Override public CardData addedToHandBy(CardInstance c) {
            Object[] added = addedFromDeck.get(c.uid);
            return added != null && c.zone() == ZoneType.HAND && (int) added[0] == c.incarnation() ? (CardData) added[1] : null;
        }

        @Override public void returnToHand(CardInstance c) {
            if (shielded(c) || necroLocked(c)) return;
            if (c.zone() == ZoneType.DECK && (ruleActive(EffectParts.RestrictionKind.DECK_LOCKED)          // Deck Lockdown
                    || ruleActive(EffectParts.RestrictionKind.NO_SEARCH))) return;                     // Thunder King Rai-Oh
            if (c.zone() == ZoneType.DECK && (deckToHandLockTurn == state.turnNumber() || deckAddsBlocked(c.owner))) return;
            if (!paying && shuffledInsteadOfHand(c)) { shuffleIntoDeckOf(c, c.owner); return; }
            ZoneType from = c.zone();
            int holder = c.controller();
            boolean monster = c.data.isMonster() && from == ZoneType.MONSTER_ZONE;
            boolean hidden = from == ZoneType.DECK || (from == ZoneType.EXTRA_DECK && !c.isFaceUp());
            moveCard(c, ZoneType.HAND, -1);
            if (c.zone() == ZoneType.HAND) returnedByEffect(c, from);
            if (from == ZoneType.DECK && c.zone() == ZoneType.HAND) addedFromDeck.put(c.uid, new Object[]{c.incarnation(), source.data});
            if (monster && !paying && c.zone() == ZoneType.HAND)        // Major Riot : qui a renvoyé quoi
                for (int i = events.size() - 1; i >= 0; i--)
                    if (events.get(i) instanceof DuelEvent.CardMoved mv && mv.uid() == c.uid) {
                        fieldToHand.put(mv, new int[]{controller, holder});
                        break;
                    }
            // recherche dans une zone cachée : la carte est montrée à l'adversaire
            if (hidden)
                events.add(new DuelEvent.CardRevealed(c.controller(), c.uid, c.data.id()));
        }

        /** Events « returned by a card effect » (Madolche Ticket) : pas les coûts. */
        private void returnedByEffect(CardInstance c, ZoneType from) {
            if (paying || from != ZoneType.GRAVEYARD && !from.isOnField()) return;
            boolean faceUp = from == ZoneType.GRAVEYARD || wasFaceUpWhenItLeftTheField(c);
            events.add(new DuelEvent.ReturnedByEffect(c.uid, from, from.isOnField() ? controllerWhenItLeftTheField(c) : c.owner, faceUp, controller));
        }

        @Override public void draw(int player, int count) {
            player = swapped(player);
            if (DuelEngine.this.effectDrawsBlocked(player)) return;
            for (int i = 0; i < count; i++) {
                int from = events.size();
                boolean drawn = DuelEngine.this.draw(player);
                for (DuelEvent ev : List.copyOf(events.subList(Math.min(from, events.size()), events.size())))
                    if (ev instanceof DuelEvent.CardDrawn cd) {
                        effectDraws.add(ev);
                        if (effectDrawTurn[cd.player()] != state.turnNumber()) { effectDrawTurn[cd.player()] = state.turnNumber(); effectDrawCount[cd.player()] = 0; }
                        effectDrawCount[cd.player()]++;
                        if (resolving != null && drawDiscards.contains(resolving.number())) {   // Muko
                            CardInstance c = state.card(cd.uid());
                            events.add(new DuelEvent.CardRevealed(cd.player(), c.uid, c.data.id()));
                            discard(c);
                        }
                    }
                if (!drawn) return;
            }
        }

        @Override public boolean nonPendulumSpecialSummonedThisTurn(int player) { return nonPendulumTurn[player] == state.turnNumber(); }
        @Override public boolean specialSummonedThisTurn(int player) { return specialSummonTurn[player] == state.turnNumber(); }
        @Override public boolean otherSpecialSummonedThisTurn(int player, CardInstance except) {
            return specialSummonOrigins.stream().anyMatch(s -> s[0] == state.turnNumber() && s[1] == player && s[2] != except.uid);
        }
        @Override public boolean specialSummonedOutsideExtraThisTurn(int player) {
            return specialSummonOrigins.stream().anyMatch(s -> s[0] == state.turnNumber() && s[1] == player && s[3] == 1);
        }

        @Override public void negateGraveyardActivationsThisTurn() { silentMutation = true; graveActivationNegationTurn = state.turnNumber(); }

        /** Black-Winged Dragon : des dommages d'effet deviennent 1 Compteur sur ce monstre. */
        private boolean damageBecomesCounter(int player) {
            for (CardInstance m : state.player(player).monsters())
                if (m.isFaceUp() && restricted(m, EffectParts.RestrictionKind.EFFECT_DAMAGE_BECOMES_COUNTER)) {
                    setCardCounter(m, "shown_counter", cardCounter(m, "shown_counter") + 1);
                    return true;
                }
            return false;
        }

        private boolean reflectsEffectDamage(int player) {
            return state.player(player).monsters().stream().anyMatch(m -> m.isFaceUp() && m.position().isAttack()
                    && restricted(m, EffectParts.RestrictionKind.REFLECTS_EFFECT_DAMAGE));
        }

        @Override public void inflictDamage(int player, int amount) {
            if (amount <= 0) return;
            player = swapped(player);
            if (resolving != null && damageToLpLinks.contains(resolving.number()) && !recoveryReversedFor(player)) {
                changeLp(player, amount);
                return;
            }
            if (damageBlocked(player, source, false)) return;                     // Hallowed Life Barrier
            if (resolving != null) {
                Integer negated = damageNegations.get(resolving.number());           // Trap of Board Eraser
                if (negated != null && (negated == player || negated == -1)) {
                    if (damageAbsorbs.getOrDefault(resolving.number(), -1) == player) changeLp(player, amount);
                    return;
                }
                Integer redirected = damageRedirects.get(resolving.number());        // Barrel Behind the Door
                if (redirected != null && redirected == player) {
                    player = DuelState.opponentOf(player);
                    if (doubledDamageLinks.contains(resolving.number())) amount *= 2;
                }
            }
            if (controller != player && (reflectsEffectDamage(player) || reflectedEffectDamage[player] == state.turnNumber()
                    || state.player(player).monsters().stream().anyMatch(m -> m.isFaceUp()
                            && restricted(m, EffectParts.RestrictionKind.REFLECTS_OPPONENT_EFFECT_DAMAGE))))
                player = controller;                                  // Dragon Knight Draco-Equiste, Extra Veiler, Number 14
            if (shruggedOff(player, amount)) return;                              // Trapeze Magician : ni dommage, ni LP à la place
            if (damageToLp(player, true)) { changeLp(player, amount); return; }
            if (damageBecomesCounter(player)) return;
            if (halvedEffectDamage[player] == state.turnNumber()) amount = (amount + 1) / 2;
            for (int n = activeRules(EffectParts.RestrictionKind.HALVE_EFFECT_DAMAGE); n > 0; n--) amount /= 2;   // Ghostrick Mansion
            if (shruggedOff(player, amount)) return;
            if (effectDamageTurn != state.turnNumber()) { effectDamageTurn = state.turnNumber(); effectDamageCount[0] = effectDamageCount[1] = 0; }
            effectDamageCount[player]++;
            amount = firstDamageDoubled(player, amount);
            events.add(new DuelEvent.EffectDamage(player, amount, source == null ? -1 : source.uid));
            changeLp(player, -amount);
        }
        @Override public void reflectEffectDamageThisTurn(int player) { reflectedEffectDamage[player] = state.turnNumber(); }

        @Override public void gainLifePoints(int player, int amount) {
            if (amount <= 0) return;
            if (recoveryReversedFor(swapped(player))) inflictDamage(player, amount);       // Bad Reaction to Simochi
            else changeLp(swapped(player), amount);
        }



        @Override public void discardRandom(int player, int count) {
            for (int i = 0; i < count; i++) {
                List<CardInstance> hand = state.player(player).hand();
                if (hand.isEmpty()) return;
                CardInstance c = hand.get(rng.nextInt(hand.size()));
                events.add(new DuelEvent.CardDiscarded(c.uid, player));
                moveCard(c, graveOrBanish(c), -1);
                if (!paying) events.add(new DuelEvent.SentByEffect(c.uid, ZoneType.HAND, controller));
            }
        }

        @Override public void shuffleDeck(int player) { silentMutation = true; state.shuffleDeck(player, rng); }

        @Override public void swapDeckAndGraveyard(int player) {
            silentMutation = true;
            var ps = state.player(player);
            List<CardInstance> deck = List.copyOf(ps.deck()), grave = List.copyOf(ps.graveyard());
            for (CardInstance c : deck) state.moveCard(c, ZoneType.GRAVEYARD, c.owner, -1);
            for (CardInstance c : grave) state.moveCard(c, c.data.isExtraDeck() ? ZoneType.EXTRA_DECK : graveToDeckBanished(c) ? ZoneType.BANISHED : ZoneType.DECK, c.owner, -1);
            for (CardInstance c : grave) {
                CardInstance moved = state.card(c.uid);
                if (moved != null && moved.zone() == ZoneType.DECK) returnedByEffect(moved, ZoneType.GRAVEYARD);
            }
            state.shuffleDeck(player, rng);
        }

        @Override public void sendToDeckBottom(CardInstance c) {
            if (necroLocked(c) || stuckOnField(c)) return;
            if (banishedIfItLeaves(c, ZoneType.DECK) || graveToDeckBanished(c)) { moveCard(c, ZoneType.BANISHED, -1); return; }
            ZoneType from = c.zone();
            if (from.isOnField()) onLeaveField(c);
            CardInstance moved = state.moveCard(c, ZoneType.DECK, c.owner, -1);       // -1 = dessous du deck
            carryLeaveInfo(c, moved);                                                  // nouvelle instance dans le Deck
            events.add(new DuelEvent.CardMoved(moved.uid, from, moved.zone()));   // Extra Deck pour une Synchro
            returnedByEffect(moved, from);
        }

        @Override public void endBattlePhase() {
            if (state.phase() != Phase.BATTLE) return;
            recordAttackEnd();
            pendingAttack = null;
            replayAttacker = -1;
            setPhase(Phase.BATTLE, BattleStep.END);
            if (ruleActive(EffectParts.RestrictionKind.NO_MAIN_PHASE_2)) endPhaseNow = true;
            else setPhase(Phase.MAIN2, null);
        }

        int costValue;

        @Override public void setCostValue(int value) { costValue = value; }
        @Override public int costValue() { return costValue; }

        @Override public boolean activationCostsWaived() { return restricted(source, EffectParts.RestrictionKind.ACTIVATION_COSTS_WAIVED); }

        @Override public CardInstance randomOf(List<CardInstance> cards) {
            silentMutation = true;
            return cards.isEmpty() ? null : cards.get(rng.nextInt(cards.size()));
        }

        @Override public void payLifePoints(int amount) {
            if (paying && activationCostsWaived()) return;
            // Spell Economics : pas de LP à payer pour ACTIVER une Magie (coût d'activation ; l'entretien d'une Magie face recto reste dû)
            if (paying && source.data.isMonster() && restricted(source, EffectParts.RestrictionKind.NO_LP_COSTS)) return;
            if (paying && lpToCounter != null && amount > 0) {                   // Brain Research Lab
                setCardCounter(lpToCounter, "shown_counter", cardCounter(lpToCounter, "shown_counter") + 1);
                lpToCounter = null;
                return;
            }
            if (paying && source.data.isSpell()
                    && restrictedBySourceOpponent(source, 1 - controller, EffectParts.RestrictionKind.SPELLS_FREE_OF_LP_COST)) return;
            if (amount > 0) lpPaidThisTurn[controller] += amount;
            changeLp(controller, -amount);
        }

        @Override public void payLifePointsOf(int player, int amount) {
            if (amount > 0) lpPaidThisTurn[player] += amount;
            changeLp(player, -amount);
        }

        @Override public void blockSynchroAndXyzSummons(int lastTurn) {
            silentMutation = true;
            noSynchroXyzUntil = Math.max(noSynchroXyzUntil, lastTurn);
        }
        @Override public boolean wasRitualOrFusionSummoned(CardInstance c) {
            return c.zone() == ZoneType.MONSTER_ZONE && counter(c, RITUAL_FUSION_KEY) == 1;
        }
        @Override public void markExcavated(List<CardInstance> cards) { cards.forEach(c -> excavatedNow.add(c.uid)); }
        @Override public boolean excavatedAndSent(CardInstance c) {
            Integer life = excavatedSent.get(c.uid);
            return life != null && life == c.incarnation() && c.zone() == ZoneType.GRAVEYARD;
        }
        @Override public void reveal(CardInstance c) { events.add(new DuelEvent.CardRevealed(c.controller(), c.uid, c.data.id())); }

        @Override public int randomIndex(int bound) {
            if (answerIndex < answers.size()) return answers.get(answerIndex++).getFirst();   // rejeu : même tirage
            int r = rng.nextInt(Math.max(1, bound));
            try { answers.add(List.of(r)); answerIndex++; } catch (UnsupportedOperationException ignored) {}   // hors chaîne : pas de rejeu
            return r;
        }

        @Override public boolean tossCoin() { return tossCoins(1).getFirst(); }

        @Override public List<Boolean> tossCoins(int n) { return tossCoinsFor(controller, n); }

        List<Boolean> tossCoinsFor(int who, int n) {
            List<Boolean> result = recordedTosses(n);
            // Second Coin Toss : le joueur voit le résultat et peut tout relancer (avant que le lancer soit annoncé)
            boolean canAsk = mayAsk()                       // Duel déjà modifié : la question suspend le maillon
                    && secondTossUsed[who] != state.turnNumber() && maySecondToss(who);
            if (canAsk) {
                int heads = (int) result.stream().filter(b -> b).count();
                String keep = n == 1 ? (heads == 1 ? "ygocraft.option.coin_keep_heads" : "ygocraft.option.coin_keep_tails")
                        : "ygocraft.option.coins_keep_" + heads + "_of_" + n;
                if (chooseOption(who, "ygocraft.select.second_coin_toss", List.of(keep, "ygocraft.option.coin_redo")) == 1) {
                    secondTossUsed[who] = state.turnNumber();
                    result = recordedTosses(n);
                }
            }
            for (boolean heads : result) events.add(new DuelEvent.CoinTossed(who, heads));
            return result;
        }

        /** Résultats tirés une seule fois puis rejoués à l'identique quand le script est relancé après un choix. */
        private List<Boolean> recordedTosses(int n) {
            return recordedTosses(n, 2).stream().map(i -> i == 1).toList();
        }

        /** {@code n} tirages entre 0 et {@code faces - 1} (pièce : 2, dé : 6, rendu en 1-6), rejoués à l'identique. */
        private List<Integer> recordedTosses(int n, int faces) {
            if (answerIndex < answers.size()) return answers.get(answerIndex++);
            List<Integer> out = new ArrayList<>();
            for (int i = 0; i < n; i++) out.add(faces == 2 ? (rng.nextBoolean() ? 1 : 0) : 1 + rng.nextInt(faces));
            if (answers instanceof ArrayList<List<Integer>> list) {
                list.add(out);
                answerIndex++;
            }
            return out;
        }

        @Override public CardInstance attacker() { return pendingAttack == null ? null : state.card(pendingAttack[0]); }

        @Override public CardInstance attackTarget() {
            return pendingAttack == null || pendingAttack[1] == Action.DeclareAttack.DIRECT ? null : state.card(pendingAttack[1]);
        }

        @Override public ChainLink respondingTo() { return state.chain().top(); }

        @Override public ChainLink resolvingLink() { return resolving; }

        @Override public void negateActivation(ChainLink link) {
            if (link == null || activationUnnegatable(link)) return;
            negatedLinks.add(link.number());
            activationNegated(link);
            annulScale(link);
            events.add(new DuelEvent.ActivationNegated(link.number(), link.source().uid, resolving == null ? -1 : resolving.controller(),
                    link.effect().type() == EffectType.CARD_ACTIVATION ? link.controller() : -1));
            destroyAnywhere(link.source());   // Terrain, ou effet activé depuis la main ; ailleurs (Cimetière…) sans effet
        }

        @Override public boolean negateActivationOnly(ChainLink link) {
            if (link == null || activationUnnegatable(link)) return false;
            negatedLinks.add(link.number());
            activationNegated(link);
            annulScale(link);
            events.add(new DuelEvent.ActivationNegated(link.number(), link.source().uid, resolving == null ? -1 : resolving.controller(),
                    link.effect().type() == EffectType.CARD_ACTIVATION ? link.controller() : -1));
            return true;
        }

        @Override public int banishedByMonsterEffectOf(CardInstance c) {
            int[] v = monsterBanishers.get(c.uid);
            return v != null && c.zone() == ZoneType.BANISHED && v[0] == c.incarnation() ? v[1] : -1;
        }

        @Override public boolean activatedFromHand(ChainLink link) { return handLinks.contains(link.number()); }
        @Override public boolean detachedToActivate(ChainLink link) { return detachCostLinks.contains(link.number()); }
        @Override public boolean paidLifePoints(ChainLink link) { return lpCostLinks.contains(link.number()); }
        @Override public ZoneType activationZone(ChainLink link) {
            Object[] o = linkOrigins.get(link.number());
            return o == null ? link.source().zone() : (ZoneType) o[0];
        }
        @Override public CardInstance sourceStillThere(ChainLink link) {
            CardInstance c = state.card(link.source().uid);
            Object[] o = linkOrigins.get(link.number());
            return c != null && (o == null || (int) o[1] == c.incarnation()) ? c : null;
        }
        @Override public boolean activatedFromGraveyard(ChainLink link) { return graveyardLinks.contains(link.number()); }
        @Override public boolean activatedFromMonsterZone(ChainLink link) { return fieldMonsterLinks.contains(link.number()); }
        @Override public boolean activatedBySpecialSummonedMonster(ChainLink link) { return specialMonsterLinks.contains(link.number()); }

        @Override public void setFaceDownAgain(CardInstance c) {
            if (c.zone() != ZoneType.SPELL_TRAP_ZONE || !c.isFaceUp()) return;
            c.setFaceUp(false);                                  // tour de Pose inchangé : la carte reste activable
            events.add(new DuelEvent.SpellTrapSet(c.uid, c.controller()));
        }

        @Override public void setAgain(CardInstance c) {
            setFaceDownAgain(c);
            c.setTurnPlaced(state.turnNumber());
        }

        @Override public boolean swapForThisBattle(CardInstance attacker, CardInstance target) {
            int a = attacker.controller(), t = target.controller();
            if (pendingAttack == null || a == t || attacker.zone() != ZoneType.MONSTER_ZONE || target.zone() != ZoneType.MONSTER_ZONE
                    || !controlCanChange() || controlLocked(attacker) || controlLocked(target)) return false;
            state.swapControl(attacker, target);
            controlReturns.add(new Object[]{attacker, attacker.incarnation(), a});
            controlReturns.add(new Object[]{target, target.incarnation(), t});
            events.add(new DuelEvent.ControlChanged(attacker.uid, a, t));
            events.add(new DuelEvent.ControlChanged(target.uid, t, a));
            mirroredAttack = attackSerial;
            pendingAttack[2] = state.player(DuelState.opponentOf(attacker.controller())).monsters().size();
            return true;
        }

        @Override public boolean battleInsteadThenEndBattlePhase(CardInstance attacker, CardInstance target) {
            if (pendingAttack == null || attacker.zone() != ZoneType.MONSTER_ZONE || !attacker.position().isAttack() || !attacker.isFaceUp()
                    || attacker.controller() != state.turnPlayer() || target.zone() != ZoneType.MONSTER_ZONE || target.controller() == attacker.controller()
                    || shielded(attacker) || shielded(target) || restricted(attacker, EffectParts.RestrictionKind.CANNOT_ATTACK)) return false;
            silentMutation = true;
            recordAttackEnd();
            pendingAttack = new int[]{attacker.uid, target.uid, state.player(target.controller()).monsters().size()};
            forcedBattle = true;
            return true;
        }

        @Override public boolean negateEffect(ChainLink link) {
            if (link == null || activationUnnegatable(link) || link.source().zone() == ZoneType.MONSTER_ZONE
                    && ignoresHoleTrap(source, link.source())) return false;
            silentMutation = true;
            negatedEffectLinks.add(link.number());
            return true;
        }

        @Override public void reorderDeckTop(int player, List<CardInstance> topFirst) {
            silentMutation = true;
            state.reorderDeckTop(player, topFirst);
        }

        /** Dodger Dragon (Invocation Normale) ; Sophia (toute Invocation). */
        private boolean summonNegationProof(CardInstance monster) {
            return summonCannotBeNegated(monster) || hasOwnRule(monster, EffectParts.RestrictionKind.SUMMON_CANNOT_BE_NEGATED)
                    || (hasOwnRule(monster, EffectParts.RestrictionKind.NORMAL_SUMMON_CANNOT_BE_NEGATED)
                    || restricted(monster, EffectParts.RestrictionKind.NORMAL_SUMMONS_OF_CANNOT_BE_NEGATED)) && beingNormalSummoned(monster)
                    || beingPendulumSummonProof(monster);
        }

        @Override public void negateSummon(CardInstance monster) {
            if (monster.zone() != ZoneType.MONSTER_ZONE) return;
            if (summonNegationProof(monster)) return;
            annulled.put(monster.uid, monster.incarnation());
            events.add(new DuelEvent.SummonNegated(monster.uid));
            negatingSummon = true;
            destroy(monster);
            negatingSummon = false;
            monster.clearProperlySummoned();                    // Invocation annulée : jamais « Invoqué correctement »
        }

        @Override public void negateSummonToHand(CardInstance monster) {
            if (monster.zone() != ZoneType.MONSTER_ZONE) return;
            if (summonNegationProof(monster)) return;
            annulled.put(monster.uid, monster.incarnation());
            events.add(new DuelEvent.SummonNegated(monster.uid));
            returnToHand(monster);
            monster.clearProperlySummoned();
        }

        @Override public List<CardInstance> beingSummoned() {
            // fenêtre de Standby Phase : Invocations différées faites sans chaîne en y entrant (Revival Jam ; EDOPro : EVENT_SPSUMMON)
            boolean standby = "standby_phase".equals(responseWindow) && state.chain().isEmpty();
            if (responseWindow == null || !responseWindow.startsWith("summon:") && !standby) return List.of();
            List<CardInstance> out = new ArrayList<>();
            boolean afterStandby = !standby;
            for (DuelEvent ev : recentEvents)
                if (ev instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY) afterStandby = true;
                else if (afterStandby && ev instanceof DuelEvent.Summoned s && state.card(s.uid()) != null && state.card(s.uid()).zone() == ZoneType.MONSTER_ZONE)
                    out.add(state.card(s.uid()));
            // Laser Qlip : rien à annuler (EDOPro, EFFECT_CANNOT_DISABLE_SUMMON : pas de fenêtre d'annulation)
            out.removeIf(m -> restricted(m, EffectParts.RestrictionKind.NORMAL_SUMMONS_OF_CANNOT_BE_NEGATED) && beingNormalSummoned(m)
                    || beingPendulumSummonProof(m));
            return out;
        }

        /** Mayosenju Daibak : son Invocation par Pendule ne peut pas être annulée. */
        private boolean beingPendulumSummonProof(CardInstance c) {
            return wasPendulumSummoned(c) && summonedThisTurn(c) && hasOwnRule(c, EffectParts.RestrictionKind.PENDULUM_SUMMON_CANNOT_BE_NEGATED);
        }

        @Override public boolean beingNormalSummoned(CardInstance c) {
            if (responseWindow == null || !responseWindow.startsWith("summon:") || c.zone() != ZoneType.MONSTER_ZONE) return false;
            for (DuelEvent ev : recentEvents)
                if (ev instanceof DuelEvent.Summoned s && s.uid() == c.uid && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE)) return true;
            return false;
        }

        @Override public void modifyStatsUntil(CardInstance c, int atk, int def, Until until) {
            if (c.zone() != ZoneType.MONSTER_ZONE || shielded(c)) return;
            silentMutation = true;
            c.addStatModifier(atk, def);
            tempMods.add(new Object[]{c, c.incarnation(), atk, def, until, state.turnNumber(), controller});
        }

        @Override public int originalAtk(CardInstance c) { return DuelEngine.this.originalAtk(c); }

        @Override public void setFinalAtkThisTurn(CardInstance c, int value) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            setFinal(c, value, true);
        }

        @Override public void setFinalAtkUntilTurn(CardInstance c, int value, int lastTurn) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            setFinal(c, value, true, lastTurn);
        }

        @Override public void setRankThisTurn(CardInstance c, int n) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            c.setRankThisTurn(n);
        }

        @Override public void useRankAsXyzLevelThisTurn(CardInstance c) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            rankAsLevel.put(c.uid, new int[]{c.incarnation(), state.turnNumber()});
        }

        @Override public void reduceRank(CardInstance c, int n) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            c.reduceRank(n);
        }

        @Override public boolean specialSummonedOutsideArchetypeThisTurn(int player, String archetype) {
            return specialSummonData.stream().anyMatch(s -> (int) s[0] == state.turnNumber() && (int) s[1] == player
                    && !com.ygocraft.engine.effect.Filters.isArchetype((CardInstance) s[2], archetype));
        }
        @Override public boolean specialSummonedOtherAttributeThisTurn(int player, com.ygocraft.engine.card.Attribute attribute) {
            return specialSummonOrigins.stream().anyMatch(s -> s[0] == state.turnNumber() && s[1] == player && (s[5] & 1 << attribute.ordinal()) == 0);
        }

        @Override public boolean activatedMonsterEffectOfOtherAttributeThisTurn(int player, com.ygocraft.engine.card.Attribute attribute) {
            return monsterActivations.stream().anyMatch(a -> a[0] == state.turnNumber() && a[1] == player && (a[2] & 1 << attribute.ordinal()) == 0);
        }

        @Override public boolean specialSummonedOtherRaceThisTurn(int player, com.ygocraft.engine.card.MonsterRace race) {
            return specialSummonOrigins.stream().anyMatch(s -> s[0] == state.turnNumber() && s[1] == player && s[4] != race.ordinal());
        }

        @Override public void setFinalAtkUntilMyNextStandby(CardInstance c, int value) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            setFinal(c, value, true, -1);
            FinalStat mine = finalAtk.get(c.uid);
            int turn = state.turnNumber(), me = controller;
            watchEvents(turn + 4, (ctx, e) -> {
                if (!(e instanceof DuelEvent.PhaseChanged p) || p.phase() != Phase.STANDBY || state.turnPlayer() != me
                        || state.turnNumber() == turn) return false;
                finalAtk.remove(c.uid, mine);
                return true;
            });
        }

        @Override public List<CardData> equipSpellsWhenItLeftTheField(CardInstance c) { return leftFieldEquipSpells.getOrDefault(c, List.of()); }

        @Override public void negateTargetingAndProtectPendulumZonesThisTurn() {
            silentMutation = true;
            pendulumWardTurn[controller] = state.turnNumber();
        }

        @Override public boolean wasSummonedFromDeck(CardInstance c) {
            return c.zone() == ZoneType.MONSTER_ZONE && Integer.valueOf(c.incarnation()).equals(deckSummoned.get(c.uid));
        }

        @Override public List<CardData> summonMaterialData(CardInstance c) {
            Object[] m = summonMaterialData.get(c.uid);
            if (m == null || (int) m[0] != c.incarnation()) return List.of();
            @SuppressWarnings("unchecked") List<CardData> list = (List<CardData>) m[1];
            return list;
        }

        @Override public boolean wasSummonedFromExtra(CardInstance c) {
            return c.zone() == ZoneType.MONSTER_ZONE && Integer.valueOf(c.incarnation()).equals(extraSummoned.get(c.uid));
        }

        @Override public void standOff(CardInstance a, CardInstance b) {
            standOffs.put(a.uid, new int[]{a.incarnation(), b.uid, b.incarnation(), source.uid});
            standOffs.put(b.uid, new int[]{b.incarnation(), a.uid, a.incarnation(), source.uid});
            EffectParts.CardFilter held = (ctx, c) -> standOffHolds(c);
            for (var kind : List.of(EffectParts.RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, EffectParts.RestrictionKind.CANNOT_ATTACK,
                    EffectParts.RestrictionKind.CANNOT_CHANGE_POSITION))
                restrictUntilEndOfTurn(kind, held, Integer.MAX_VALUE);
        }

        @Override public void setFinalAtkUntilDamageStepEnds(CardInstance c, int value) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            // EDOPro : SET_ATTACK_FINAL retire pour de bon les modifications « single » antérieures ; les Équipements restent
            for (Object[] m : tempMods) if (m[0] == c && !(m[2] instanceof int[])) m[2] = 0;
            int equips = 0;
            for (int[] eq : equipBonus.values()) if (eq[0] == c.uid) equips += eq[1];
            c.addStatModifier(equips - c.atkModifier(), 0);
            setFinal(c, value, true, -1);
            damageStepFinals.put(c.uid, finalAtk.get(c.uid));
        }

        @Override public void setFinalAtkForDamageCalculation(CardInstance c, int value) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            FinalStat before = finalAtk.get(c.uid);
            setFinal(c, value, true);
            calculationFinals.add(new Object[]{c.uid, before, finalAtk.get(c.uid)});
        }

        @Override public void setFinalDefUntilDamageStepEnds(CardInstance c, int value) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            for (Object[] m : tempMods) if (m[0] == c && !(m[3] instanceof int[])) m[3] = 0;
            int equips = 0;
            for (int[] eq : equipBonus.values()) if (eq[0] == c.uid) equips += eq[2];
            c.addStatModifier(0, equips - c.defModifier());
            setFinal(c, value, false, -1);
            damageStepDefFinals.put(c.uid, finalDef.get(c.uid));
        }

        @Override public void shieldForThisBattle(CardInstance c) {
            unaffectedDuringThisAttack(c);
            battleShield = new int[]{c.uid, c.incarnation(), attackSerial};
        }

        @Override public void shiftPendulumScaleThisTurn(CardInstance c, int delta) {
            if (!inPendulumZone(c) || shielded(c)) return;
            silentMutation = true;
            int[] old = scaleTurnShifts.get(c.uid);
            int before = old != null && old[0] == c.incarnation() && old[1] == state.turnNumber() ? old[2] : 0;
            scaleTurnShifts.put(c.uid, new int[]{c.incarnation(), state.turnNumber(), before + delta});
        }

        @Override public void setFinalAtk(CardInstance c, int value) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            setFinal(c, value, true, -1);
        }

        @Override public void dropOwnFinalStats(int value) {
            for (Map<Integer, FinalStat> m : List.of(finalAtk, finalDef)) {
                FinalStat f = m.get(source.uid);
                if (f != null && f.incarnation() == source.incarnation() && f.value() == value) { silentMutation = true; m.remove(source.uid); }
            }
        }

        @Override public void setFinalDef(CardInstance c, int value) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            setFinal(c, value, false, -1);
        }

        @Override public boolean canBanish() { return !banishForbidden(controller); }

        @Override public boolean destroyedMonsterByBattleThisTurn(CardInstance c) { return !battleKills.getOrDefault(c.uid, List.of()).isEmpty(); }

        @Override public void setFinalDefThisTurn(CardInstance c, int value) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            setFinal(c, value, false);
        }

        @Override public void setOriginalAtk(CardInstance c, int value, Until until) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            int[] entry = c.setOriginalAtk(value);
            if (until != null) tempMods.add(new Object[]{c, c.incarnation(), entry, 0, until, state.turnNumber()});
        }

        @Override public int originalDef(CardInstance c) { return originalStat(c, false); }

        @Override public void setOriginalDef(CardInstance c, int value, Until until) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            int[] entry = c.setOriginalDef(value);
            if (until != null) tempMods.add(new Object[]{c, c.incarnation(), entry, 0, until, state.turnNumber()});
        }

        @Override public void preventBattleDamage(int player) { silentMutation = true; noBattleDamage[player] = true; }
        @Override public void reflectBattleDamageThisBattle(int player) {
            if (pendingAttack == null) return;
            silentMutation = true;
            reflectAttack = attackSerial;
            reflectPlayer = player;
        }

        @Override public boolean usedWhileFaceUp(String key) {
            return usedWhileFaceUp.contains(source.uid + ":" + source.incarnation() + ":" + key);
        }

        @Override public void markUsedWhileFaceUp(String key) {
            silentMutation = true;
            usedWhileFaceUp.add(source.uid + ":" + source.incarnation() + ":" + key);
        }

        @Override public void adjustEquipBonus(CardInstance equipCard, int atk, int def) {
            int[] eq = equipBonus.get(equipCard.uid);
            if (eq == null) return;
            CardInstance m = state.card(eq[0]);
            if (m == null || m.zone() != ZoneType.MONSTER_ZONE) return;
            silentMutation = true;
            m.addStatModifier(atk, def);
            eq[1] += atk;
            eq[2] += def;
        }

        @Override public CardInstance equippedMonster(CardInstance equipCard) {
            int[] eq = equipBonus.get(equipCard.uid);
            return eq == null ? null : state.card(eq[0]);
        }

        @Override public void sendToDeckTop(CardInstance c) {
            if (necroLocked(c) || stuckOnField(c)) return;
            if (banishedIfItLeaves(c, ZoneType.DECK) || graveToDeckBanished(c)) { moveCard(c, ZoneType.BANISHED, -1); return; }
            if (c.zone().isOnField() && marked(deckBottomOnLeave, c)) { sendToDeckBottom(c); return; }
            ZoneType from = c.zone();
            if (from.isOnField()) onLeaveField(c);
            CardInstance moved = state.moveCard(c, ZoneType.DECK, c.owner, 0);          // 0 = dessus du deck
            carryLeaveInfo(c, moved);                                                  // nouvelle instance dans le Deck
            events.add(new DuelEvent.CardMoved(moved.uid, from, moved.zone()));   // Extra Deck pour une Synchro
            returnedByEffect(moved, from);
        }


        @Override public boolean swapControl(CardInstance a, CardInstance b) {
            if (a.controller() == b.controller() || a.zone() != ZoneType.MONSTER_ZONE || b.zone() != ZoneType.MONSTER_ZONE
                    || shielded(a) || shielded(b) || !controlCanChange() || controlLocked(a) || controlLocked(b)) return false;
            int ca = a.controller(), cb = b.controller();
            state.swapControl(a, b);
            if (cb == a.owner) controlEnded(a);
            if (ca == b.owner) controlEnded(b);
            events.add(new DuelEvent.ControlChanged(a.uid, ca, cb));
            events.add(new DuelEvent.ControlChanged(b.uid, cb, ca));
            return true;
        }

        @Override public boolean hasAttackedThisTurn(int player) { return lastAttackTurn[player] == state.turnNumber(); }

        @Override public void markUntilDamageStepEnds(CardInstance c, String key) {
            setCardCounter(c, key, 1);
            damageStepMarks.add(new Object[]{c, key});
        }

        @Override public void boostWhileSourceFaceUp(CardInstance c, int atk, int def) {
            if (c.zone() != ZoneType.MONSTER_ZONE || shielded(c)) return;
            silentMutation = true;
            sourceBoosts.add(new int[]{source.uid, source.incarnation(), c.uid, c.incarnation(), atk, def});
        }

        @Override public boolean takeControl(CardInstance c, Until until) {
            if (shielded(c) || !controlCanChange() || controlLocked(c)) return false;
            int from = c.controller();
            if (!state.switchControl(c, controller)) return false;
            if (from != controller) events.add(new DuelEvent.ControlChanged(c.uid, from, controller));
            if (until == Until.END_OF_TURN) controlReturns.add(new Object[]{c, c.incarnation(), from});
            if (until == Until.END_OF_BATTLE_PHASE) battleControlReturns.add(new Object[]{c, c.incarnation(), from});   // Utopic Future
            return true;
        }

        @Override public boolean giveControl(CardInstance c, int player) {
            if (player != c.controller() && controlLocked(c)) return false;          // Blindly Loyal Goblin
            if (player == c.owner) controlEnded(c);
            else if (!controlCanChange()) return false;
            int from = c.controller();
            if (!state.switchControl(c, player)) return false;
            if (from != player) events.add(new DuelEvent.ControlChanged(c.uid, from, player));
            return true;
        }

        @Override public boolean giveControlUntilEndOfTurn(CardInstance c, int player) {
            int from = c.controller();
            if (from == player || !giveControl(c, player)) return false;
            controlReturns.add(new Object[]{c, c.incarnation(), from});
            return true;
        }

        @Override public void grantSecondBattlePhase(int player) {
            silentMutation = true;
            secondBattlePlayer = player;
            secondBattleTurn = state.turnPlayer() == player ? state.turnNumber() : state.turnNumber() + 1;
        }

        @Override public boolean canEquipTo(CardInstance equipCard, CardInstance monster) {
            if (monster == null || monster.zone() != ZoneType.MONSTER_ZONE || !monster.isFaceUp() || equipLocked(equipCard)) return false;
            EffectDefinition act = effect(equipCard, "activate");
            if (act == null) act = effect(equipCard, "union_equip");       // monstre Union : le monstre « approprié » de son effet
            if (act == null || act.targeting().max() != 1) return false;
            return act.targeting().filter().test(new Ctx(equipCard, equipCard.controller(), List.of()), monster);
        }

        @Override public boolean equipLocked(CardInstance equipCard) {
            return hasOwnRule(equipCard, EffectParts.RestrictionKind.EQUIPPED_ONLY_BY_ITSELF);
        }

        @Override public boolean moveEquip(CardInstance equipCard, CardInstance monster) {
            int[] eq = equipBonus.get(equipCard.uid);
            if (eq == null || eq[0] == monster.uid || !canEquipTo(equipCard, monster)) return false;
            CardInstance old = state.card(eq[0]);
            if (old != null && old.zone() == ZoneType.MONSTER_ZONE) old.addStatModifier(-eq[1], -eq[2]);
            monster.addStatModifier(eq[1], eq[2]);
            equipCard.setEquippedTo(monster.uid);
            equipBonus.put(equipCard.uid, new int[]{monster.uid, eq[1], eq[2]});
            events.add(new DuelEvent.EquipMoved(equipCard.uid, eq[0], monster.uid));
            return true;
        }

        @Override public boolean isAppropriateTarget(ChainLink link, CardInstance candidate) {
            if (candidate == null || link.targetUids().contains(candidate.uid)) return false;
            var t = link.effect().targeting();
            if (t.max() != 1) return false;
            Ctx lctx = new Ctx(link.source(), link.controller(), List.of());
            if (!t.filter().test(lctx, candidate) || !lctx.canBeTargeted(candidate)) return false;
            return t.setRule() == null || t.setRule().test(lctx, List.of(candidate));
        }

        @Override public boolean retarget(ChainLink link, CardInstance newTarget) {
            if (link.targetUids().size() != 1 || !isAppropriateTarget(link, newTarget)) return false;
            ChainLink moved = new ChainLink(link.number(), link.source(), link.effect(), link.controller(), link.speed(),
                    List.of(newTarget.uid), List.of(newTarget.incarnation()));
            replaceLink(link, moved);
            silentMutation = true;
            return true;
        }

        @Override public boolean canUseAsOwnSpell(CardInstance spell) { return !usableAsOwn(spell).isEmpty(); }

        /** Effets d'activation de cette Magie du Cimetière utilisables maintenant par ce joueur (Double Spell). */
        private List<EffectDefinition> usableAsOwn(CardInstance spell) {
            if (spell == null || spell == source || !spell.data.isSpell()
                    && !(source.data.isTrap() && spell.data.isTrap() && spell.data.trapType() == com.ygocraft.engine.card.TrapType.NORMAL) || spell.zone() != ZoneType.GRAVEYARD || prohibited(spell)) return List.of();
            // un Double Spell copié peut en copier un autre ; une Magie déjà en cours de vérification ne se revérifie pas
            if (!checkingCopies.add(spell.uid)) return List.of();
            try { return usableAsOwnNow(spell); } finally { checkingCopies.remove(spell.uid); }
        }

        private List<EffectDefinition> usableAsOwnNow(CardInstance spell) {
            if (staysFaceUpType(spell) && spell.data.spellType() != SpellType.FIELD) {     // Continue / Équipement : une zone
                PlayerState ps = state.player(controller);
                int free = 0;
                for (int i = 0; i < PlayerState.SPELL_TRAP_ZONES; i++) if (ps.spellTrapZoneUsable(i)) free++;
                if (free < (source.zone() == ZoneType.HAND ? 2 : 1)) return List.of();   // la carte qui copie en prend une
            }
            Ctx as = new Ctx(spell, controller, List.of());
            return effectsOf(spell).stream().filter(e -> e.type() == EffectType.CARD_ACTIVATION && e.condition().test(as)
                    && payable(e, as) && e.targeting().isSatisfiable(as)).toList();
        }

        @Override public boolean useAsOwnSpell(CardInstance spell) {
            List<EffectDefinition> usable = usableAsOwn(spell);
            if (usable.isEmpty() || resolving == null) return false;
            // choix (effet, cibles, coût) AVANT toute modification : la résolution peut être rejouée
            EffectDefinition e = usable.size() == 1 ? usable.getFirst() : usable.get(chooseOption(controller,   // (rejeu : 1 réponse par question)
                    "ygocraft.select.copied_effect", usable.stream().map(x -> "ygocraft.ui.action.activate." + x.key()).toList()));
            Ctx as = new Ctx(spell, controller, List.of());
            EffectParts.Targeting tg = e.targeting();
            List<CardInstance> targets = tg.required()
                    ? select(controller, "ygocraft.select.copied_targets", tg.candidates(as), tg.min(), tg.max()) : List.of();
            if (targets.size() < tg.min() || !tg.setAllowed(as, targets)) return false;
            EffectParts.CostChoice choice = e.cost().choice(new Ctx(spell, controller, targets));
            List<CardInstance> costChosen = choice == null ? List.of()
                    : select(controller, choice.promptKey(), choice.candidates(), choice.min(), choice.max());
            if (choice != null && !e.cost().chosenAllowed(new Ctx(spell, controller, targets), costChosen)) return false;
            // placée de votre côté du Terrain ; faute de zone, une Magie qui ne reste pas s'applique depuis le Cimetière (EDOPro)
            PlayerState ps = state.player(controller);
            if (spell.data.spellType() == SpellType.FIELD) {
                if (ps.fieldZone() != null) moveCard(ps.fieldZone(), ZoneType.GRAVEYARD, -1);
                moveCard(spell, ZoneType.FIELD_ZONE, 0, controller);
            } else if (ps.freeSpellTrapZone() >= 0) moveCard(spell, ZoneType.SPELL_TRAP_ZONE, ps.freeSpellTrapZone(), controller);
            if (spell.zone().isOnField()) {
                spell.setFaceUp(true);
                faceUpClock.put(spell.uid, new int[]{spell.incarnation(), ++clock});
            }
            ChainLink link = new ChainLink(resolving.number(), spell, e, controller, e.speedFor(spell.data),
                    targets.stream().map(t -> t.uid).toList(), targets.stream().map(CardInstance::incarnation).toList());
            continuation = link;
            continuationCost = () -> {                        // payé au début de sa résolution (après ce maillon)
                Ctx payCtx = new Ctx(spell, controller, targets).activationCost();
                if (choice != null) e.cost().pay(payCtx, costChosen); else e.cost().pay(payCtx);
                costValues.put(link.number(), payCtx.costValue);
            };
            return true;
        }

        /** L'activation de ce Piège, si elle peut être copiée maintenant (sans coût : Fake Feather ne paie rien). */
        @Override public boolean wasPendulumSummonedAloneFromHand(CardInstance c) {
            return marked(pendulumFromHand, c) && pendulumArrivals.equals(List.of(c.uid)) && wasPendulumSummoned(c);
        }

        private EffectDefinition holeActivation(CardInstance trap) {
            if (trap == null) return null;
            for (EffectDefinition e : effectsOf(trap))
                if (e.type() == EffectType.CARD_ACTIVATION && !e.targeting().afterCost() && e.condition().test(this)
                        && e.targeting().isSatisfiable(this)) return e;
            return null;
        }

        @Override public boolean canCopyHoleTrap(CardInstance trap) { return holeActivation(trap) != null; }

        @Override public void payCopiedMarking(CardInstance trap) {
            EffectDefinition e = holeActivation(trap);
            if (e != null && e.cost() != EffectParts.Cost.NONE) e.cost().pay(this);
        }

        private EffectDefinition copiableActivation(CardInstance trap) {
            if (trap == null) return null;
            for (EffectDefinition e : effectsOf(trap))
                if (e.type() == EffectType.CARD_ACTIVATION && !e.targeting().afterCost()
                        && (trap.data.isSpell() || e.cost() == EffectParts.Cost.NONE && e.condition().test(this))
                        && e.targeting().isSatisfiable(this)) return e;
            return null;
        }

        @Override public boolean activatedPendulumEffectThisTurn(String archetype) {
            return pendulumEffects.stream().anyMatch(o -> (int) o[0] == state.turnNumber() && (int) o[1] == controller
                    && com.ygocraft.engine.effect.Filters.isArchetype((CardInstance) o[2], archetype));
        }

        @Override public boolean canCopyTrap(CardInstance trap) { return copiableActivation(trap) != null; }

        @Override public EffectParts.Targeting trapTargeting(CardInstance trap) {
            EffectDefinition e = copiableActivation(trap);
            return e == null ? EffectParts.Targeting.NONE : e.targeting();
        }

        @Override public boolean trapThreatensDamage(CardInstance trap, int player) {
            EffectDefinition e = trap == null ? null : copiableActivation(trap);
            return e != null && e.damageThreat() != null && e.damageThreat().test(this, player);
        }

        @Override public boolean copyTrap(CardInstance trap) {
            if (trap == null || resolving == null) return false;
            for (EffectDefinition e : effectsOf(trap))
                if (e.type() == EffectType.CARD_ACTIVATION)
                    return copyResolution(new ChainLink(resolving.number(), resolving.source(), e, controller, resolving.speed(),
                            resolving.targetUids(), resolving.targetIncarnations()));
            return false;
        }

        @Override public boolean copyResolution(ChainLink link) {
            if (link == null || resolving == null) return false;
            boolean targets = link.effect().targeting().required();             // ses propres cibles, choisies à l'activation
            int own = resolving.targetUids().size() - (resolving.effect().targeting().costCard() ? 1 : 0);   // sans la carte du coût
            if (targets && own < link.effect().targeting().min()) return false;
            silentMutation = true;
            continuation = new ChainLink(resolving.number(), link.source(), link.effect(), controller, link.speed(),
                    targets ? resolving.targetUids().subList(0, own) : List.of(), targets ? resolving.targetIncarnations().subList(0, own) : List.of());
            return true;
        }

        @Override public boolean unionEquip(CardInstance union, CardInstance holder) {
            boolean fromGrave = union.zone() == ZoneType.GRAVEYARD && !necroLocked(union);      // Roll Out!
            if (!fromGrave && (union.zone() != ZoneType.MONSTER_ZONE || !union.isFaceUp()) || !canUnionEquipTo(union, holder)) return false;
            int p = union.controller();
            int zone = state.player(p).freeSpellTrapZone();
            if (zone < 0) return false;
            moveCard(union, ZoneType.SPELL_TRAP_ZONE, zone, p);
            union.clearStatModifiers();                                  // ce n'est plus un monstre : ses modifications disparaissent
            union.setFaceUp(true);
            union.setEquippedTo(holder.uid);
            equipBonus.put(union.uid, new int[]{holder.uid, 0, 0});      // le bonus est une aura de l'Union (annulable)
            unionState.put(union.uid, union.incarnation());
            events.add(new DuelEvent.Equipped(union.uid, holder.uid));
            return true;
        }

        @Override public boolean canUnionEquipTo(CardInstance union, CardInstance holder) {
            if (holder == null || holder == union || holder.zone() != ZoneType.MONSTER_ZONE || !holder.isFaceUp()
                    || holder.controller() != union.controller()) return false;
            boolean exclusive = hasOwnRule(union, EffectParts.RestrictionKind.ONE_UNION_PER_MONSTER);
            for (Map.Entry<Integer, int[]> en : equipBonus.entrySet()) {
                if (en.getValue()[0] != holder.uid) continue;
                CardInstance other = state.card(en.getKey());
                if (other != null && isUnionEquipped(other)
                        && (exclusive || hasOwnRule(other, EffectParts.RestrictionKind.ONE_UNION_PER_MONSTER))) return false;
            }
            return true;
        }

        @Override public boolean unionAccepts(CardInstance union, CardInstance holder) {
            EffectDefinition e = effect(union, "union_equip");
            return e != null && e.targeting().filter().test(new Ctx(union, union.controller(), List.of()), holder);
        }

        @Override public boolean isUnionEquipped(CardInstance c) {
            Integer inc = c == null ? null : unionState.get(c.uid);
            return inc != null && inc == c.incarnation() && c.zone() == ZoneType.SPELL_TRAP_ZONE && equipBonus.containsKey(c.uid);
        }

        @Override public boolean unionUnequip(CardInstance union, BattlePosition position) {
            return isUnionEquipped(union) && unequipAndSummon(union, position);
        }

        @Override public boolean unequipAndSummon(CardInstance union, BattlePosition position) {
            if (!equipBonus.containsKey(union.uid) || !canBeSpecialSummoned(union) || state.player(union.controller()).freeMonsterZone() < 0
                    || (!position.isFaceUp() && noFaceDown())) return false;
            int[] eq = equipBonus.remove(union.uid);
            CardInstance holder = state.card(eq[0]);
            if (holder != null && holder.zone() == ZoneType.MONSTER_ZONE) holder.addStatModifier(-eq[1], -eq[2]);
            union.setEquippedTo(null);
            unionState.remove(union.uid);
            if (specialSummon(union, union.controller(), position)) return true;
            events.add(new DuelEvent.CardDestroyed(union.uid, false));   // plus équipée et pas Invoquée : détruite (règle)
            moveCard(union, ZoneType.GRAVEYARD, -1);
            return false;
        }

        @Override public boolean usedThisTurn(String key) { return softOptUsed.contains(source.uid + ":shared:" + key); }

        @Override public boolean hardUsedThisTurn(String group) { return hardOptUsed.contains(controller + ":" + source.data.id() + ":" + group); }

        @Override public void markUsedThisTurn(String key) { silentMutation = true; softOptUsed.add(source.uid + ":shared:" + key); }

        @Override public void unaffectedDuringThisAttack(CardInstance c) {
            silentMutation = true;
            immuneAttack = new int[]{c.uid, attackSerial};
        }

        @Override public void negateOpponentGraveEffectsThisAttack() {
            silentMutation = true;
            graveLockAttack = new int[]{controller, attackSerial};
        }

        @Override public boolean battlePhaseThisTurn() { return battlePhaseTurn == state.turnNumber(); }

        @Override public long banishedByEffectOf(CardInstance c) {
            long[] v = banisherCards.get(c.uid);
            return v != null && c.zone() == ZoneType.BANISHED && v[0] == c.incarnation() ? v[1] : -1;
        }

        @Override public void surviveThisBattle(CardInstance c) {
            silentMutation = true;
            battleSurvivors.add(c.uid);
        }

        @Override public boolean equipMonsterOnSide(CardInstance monster, CardInstance holder, int side) {
            // depuis le Terrain (Relinquished), le Cimetière (Sword Hunter), la main, le Deck (Dragunity) ou banni (Sea Lancer)
            if ((monster.zone() != ZoneType.MONSTER_ZONE && monster.zone() != ZoneType.GRAVEYARD && monster.zone() != ZoneType.HAND
                    && monster.zone() != ZoneType.DECK && monster.zone() != ZoneType.BANISHED) || holder.zone() != ZoneType.MONSTER_ZONE) return false;
            int zone = state.player(side).freeSpellTrapZone();
            if (zone < 0 || monster.isToken()) return false;
            moveCard(monster, ZoneType.SPELL_TRAP_ZONE, zone, side);
            monster.setFaceUp(true);
            monster.setEquippedTo(holder.uid);
            equipBonus.put(monster.uid, new int[]{holder.uid, 0, 0});
            events.add(new DuelEvent.Equipped(monster.uid, holder.uid));
            return true;
        }

        @Override public void lockPositionThisTurn(CardInstance c) { lockPositionUntilTurn(c, state.turnNumber()); }

        @Override public void lockPositionUntilTurn(CardInstance c, int turnNumber) {
            silentMutation = true;
            positionLocks.put(c.uid, new int[]{c.incarnation(), turnNumber});
        }

        private EffectParts.Resolution then;

        @Override public void andThen(EffectParts.Resolution next) { then = next; }

        @Override public void then() { stepBreaks.add(events.size()); }

        @Override public void endPhaseNow() { silentMutation = true; endPhaseNow = true; }
        @Override public void banishWhenSourceLeaves(CardInstance m) {
            silentMutation = true;
            banishWithSource.add(new int[]{source.uid, source.incarnation(), m.uid, m.incarnation()});
        }
        @Override public void endMainPhaseNow() { silentMutation = true; endMainNow = true; }

        @Override public List<EffectContext.Activation> activationsThisTurn() {
            return activations.stream().filter(a -> a.turn() == state.turnNumber()).toList();
        }

        @Override public boolean isSpellCardActivation(DuelEvent.ChainLinkAdded added) {
            CardInstance c = state.card(added.uid());
            EffectDefinition e = c == null ? null : effect(c, added.effectKey());
            return e != null && e.type() == EffectType.CARD_ACTIVATION && spellCard(c, e);
        }

        @Override public boolean isTrapCardActivation(DuelEvent.ChainLinkAdded added) {
            CardInstance c = state.card(added.uid());
            EffectDefinition e = c == null ? null : effect(c, added.effectKey());
            return c != null && c.isTrapMonster() || e != null && e.type() == EffectType.CARD_ACTIVATION && c.data.isTrap();
        }

        @Override public boolean canAttackNow(CardInstance c) {
            if (c.zone() != ZoneType.MONSTER_ZONE || c.controller() != state.turnPlayer() || !inAttackingPosition(c)
                    || c.attacksThisTurn() >= attacksAllowed(c) && c.uid != replayAttacker) return false;
            return attackError(c.controller(), c, Action.DeclareAttack.DIRECT) == null || state.player(DuelState.opponentOf(c.controller())).monsters()
                    .stream().anyMatch(m -> attackError(c.controller(), c, m.uid) == null);
        }

        @Override public void attackAgainOnly(CardInstance attacker, CardInstance target) {
            allowAttackAgain(attacker);
            attackOnly.put(attacker.uid, new int[]{attacker.incarnation(), state.turnNumber(), target.uid});
        }

        @Override public boolean hasExtraAttack(CardInstance c) {
            return !restricted(c, EffectParts.RestrictionKind.ATTACKS_ALL_MONSTERS)
                    && !restricted(c, EffectParts.RestrictionKind.ATTACKS_ALL_LIGHT_MONSTERS)
                    && !restricted(c, EffectParts.RestrictionKind.ATTACKS_ALL_SPECIAL_SUMMONED) && attacksAllowed(c) > 1;
        }

        @Override public int battleDamageTimesThisTurn(int player) {
            return battleDamageTurn[player] == state.turnNumber() ? battleDamageTimes[player] : 0;
        }

        @Override public void attackAgainInARow(CardInstance c) {
            allowAttackAgain(c);
            chainAttacker = c.uid;
        }

        @Override public void allowAttackAgain(CardInstance c) {
            silentMutation = true;
            extraAttacks.put(c.uid, new int[]{c.incarnation(), state.turnNumber(), Math.max(1, c.attacksThisTurn())});
        }

        @Override public void allowAttacks(CardInstance c, int times) {
            silentMutation = true;
            extraAttacks.put(c.uid, new int[]{c.incarnation(), state.turnNumber(), times - 1});
        }

        @Override public void negateNextAttackThisTurn() {
            silentMutation = true;
            nextAttackNegatedBy = source;
            nextAttackNegatedOn = state.turnNumber();
        }

        @Override public void replaceEffect(ChainLink link, EffectParts.Resolution effect) {
            silentMutation = true;
            replaceLink(link, new ChainLink(link.number(), link.source(),
                    EffectDefinition.builder(link.effect().key(), link.effect().type()).resolve(effect).build(), link.controller(), link.speed(), List.of(), List.of()));
        }

        @Override public void replaceEffectDestroyingSpellTraps(ChainLink link, EffectParts.Resolution effect) {
            silentMutation = true;
            replaceLink(link, new ChainLink(link.number(), link.source(), EffectDefinition.builder(link.effect().key(), link.effect().type())
                    .destroysSpellTraps(c -> true).resolve(effect).build(), link.controller(), link.speed(), List.of(), List.of()));
        }

        @Override public void forbidAttackUntilTurn(CardInstance c, int turnNumber) {
            silentMutation = true;
            attackBans.put(c.uid, new int[]{c.incarnation(), turnNumber});
        }

        @Override public void destroyAtEndPhaseOfTurn(CardInstance c, int turnNumber) {
            if (targetImmune().contains(lifeKey(c))) return;
            silentMutation = true;
            // un délai en tours (Steel Scorpion : « 2e tour adverse ») est un compte de tours que Pyro Clock peut avancer
            delayedDestroy.add(new Object[]{c, c.incarnation(), turnNumber, source, turnNumber > state.turnNumber()});
        }

        @Override public List<CardInstance> cardsSummonedThisTurn() {
            return turnSummons.entrySet().stream().filter(en -> en.getValue()[1] == state.turnNumber()).map(en -> state.card(en.getKey()))
                    .filter(java.util.Objects::nonNull).toList();
        }

        @Override public void restrictTributeToArchetype(CardInstance c, String archetype) {
            silentMutation = true;
            tributeOnlyFor.put(c.uid, archetype);
        }

        @Override public void absorbDamage(ChainLink link, int player) { negateDamage(link, player); damageAbsorbs.put(link.number(), player); }

        @Override public boolean wasDestroyedByBattleThisTurn(CardInstance c) {
            return battleKills.values().stream().anyMatch(l -> l.contains(c.uid));
        }

        @Override public int cardCounter(CardInstance c, String key) {
            int[] v = cardCounters.get(c.uid + ":" + key);
            return v == null || v[0] != c.incarnation() ? 0 : v[1];
        }

        @Override public int previousCardCounter(CardInstance c, String key) {
            int[] v = cardCounters.get(c.uid + ":" + key);
            return v == null || v[0] != c.incarnation() - 1 ? 0 : v[1];
        }

        @Override public void setLevelErasingPrior(CardInstance c, int level) {
            silentMutation = true;
            eraseLevelBonuses(c);
            setCardCounter(c, LEVEL_FIXED_KEY, level);
        }

        @Override public void setCardCounter(CardInstance c, String key, int value) {
            silentMutation = true;
            if (key.equals(A_COUNTER) && value < cardCounter(c, key)) incubate();
            if (value > cardCounter(c, key) && counterBlocked(c, key, controller)) return;
            cardCounters.put(c.uid + ":" + key, new int[]{c.incarnation(), value});
            if (key.equals(LEVEL_FIXED_KEY)) levelThisTurn.remove(c.uid);   // « devient N » passe devant un « N ce tour » antérieur
        }

        private void incubate() {
            for (CardInstance i : state.allCards())
                if (i.zone().isOnField() && i.isFaceUp() && !effectsNegated(i) && hasOwnRule(i, EffectParts.RestrictionKind.GAINS_A_COUNTER_ON_REMOVAL))
                    cardCounters.put(i.uid + ":" + A_COUNTER, new int[]{i.incarnation(), cardCounter(i, A_COUNTER) + 1});
        }

        @Override public boolean equipWithoutActivating(CardInstance equipCard, CardInstance monster) {
            if (!equipCard.data.isSpell() || equipCard.data.spellType() != SpellType.EQUIP || monster.zone() != ZoneType.MONSTER_ZONE
                    || !canEquipTo(equipCard, monster)) return false;
            int seq = state.player(controller).freeSpellTrapZone();
            if (seq < 0) return false;
            ZoneType from = equipCard.zone();
            CardInstance placed = state.moveCard(equipCard, ZoneType.SPELL_TRAP_ZONE, controller, seq);
            placed.setFaceUp(true);
            events.add(new DuelEvent.CardMoved(placed.uid, from, ZoneType.SPELL_TRAP_ZONE));
            // la résolution de sa propre activation l'équipe (bonus, règles) : même code que si elle avait été activée
            for (EffectDefinition e : effectsOf(placed))
                if (e.type() == EffectType.CARD_ACTIVATION && e.resolution() != null) {
                    e.resolution().resolve(new Ctx(placed, controller, List.of(monster)));
                    break;
                }
            if (Integer.valueOf(monster.uid).equals(placed.equippedToUid())) return true;
            moveCard(placed, ZoneType.GRAVEYARD, -1);                    // rien à équiper : elle ne reste pas sur le Terrain
            return false;
        }

        @Override public boolean equipFromHand(CardInstance equipCard, CardInstance monster, int atkBonus, int defBonus) {
            int seq = -1;
            for (int i = 0; i < 5 && seq < 0; i++) if (state.player(controller).spellTrapZoneUsable(i)) seq = i;
            if (seq < 0 || monster.zone() != ZoneType.MONSTER_ZONE) return false;
            ZoneType from = equipCard.zone();
            CardInstance placed = state.moveCard(equipCard, ZoneType.SPELL_TRAP_ZONE, controller, seq);
            placed.setFaceUp(true);
            events.add(new DuelEvent.CardMoved(placed.uid, from, ZoneType.SPELL_TRAP_ZONE));
            equip(placed, monster, atkBonus, defBonus);
            return true;
        }

        @Override public void protectTrapsDuring(com.ygocraft.engine.chain.ChainLink link) {
            silentMutation = true;
            trapShields.put(link.number(), controller);
        }

        @Override public boolean threatensMonsters(ChainLink link) {
            if (link != null && threatensTrapMonster(link)) return true;
            if (link == null || link.effect().monsterThreat() == null) return false;
            List<CardInstance> targets = link.targetUids().stream().map(state::card).filter(java.util.Objects::nonNull).toList();
            ChainLink below = state.chain().links().stream().filter(l -> l.number() == link.number() - 1).findFirst().orElse(null);
            return link.effect().monsterThreat().test(new Ctx(link.source(), link.controller(), targets), below);
        }

        /** Un effet qui détruit des Pièges (Mystical Space Typhoon) détruirait aussi un Piège-Monstre, donc un monstre. */
        private boolean threatensTrapMonster(ChainLink link) {
            return state.monstersOnField().stream().anyMatch(m -> m.isTrapMonster() && threatensTrapsOf(link, m.controller())
                    && (link.targetUids().isEmpty() || link.targetUids().contains(m.uid)));
        }

        @Override public int costValueOf(ChainLink link) { return costValues.getOrDefault(link.number(), 0); }

        @Override public boolean destroysSpellTrapsOf(ChainLink link) {
            if (link == null || link.effect().destroysSpellTraps() == null) return false;
            List<CardInstance> targets = link.targetUids().stream().map(state::card).filter(java.util.Objects::nonNull).toList();
            return link.effect().destroysSpellTraps().test(new Ctx(link.source(), link.controller(), targets));
        }

        @Override public void forbidTribute(CardInstance c, boolean onlyForTributeSummon) {
            if (c.zone() != ZoneType.MONSTER_ZONE) return;
            silentMutation = true;
            untributable.put(c.uid, new int[]{c.incarnation(), onlyForTributeSummon ? 1 : 2});
        }

        @Override public void forbidActivation(CardInstance c) {
            if (c.zone() != ZoneType.MONSTER_ZONE) return;
            silentMutation = true;
            silencedMonsters.put(c.uid, c.incarnation());
        }

        @Override public void forbidTributeExceptSummon(CardInstance c) {
            if (c.zone() != ZoneType.MONSTER_ZONE) return;
            silentMutation = true;
            untributable.put(c.uid, new int[]{c.incarnation(), 3});
        }

        @Override public void negateEffectsAnywhere(CardInstance c) {
            if (c.zone() != ZoneType.MONSTER_ZONE && c.zone() != ZoneType.GRAVEYARD) return;
            silentMutation = true;
            negatedVictims.put(c.uid, c.incarnation());
        }

        @Override public void halveBattleDamageThisTurn(int player) { silentMutation = true; halvedBattleTurn[player] = state.turnNumber(); }

        @Override public void chainAttack(CardInstance attacker, CardInstance target) {
            attackAgainOnly(attacker, target);
            chainAttacker = attacker.uid;
        }

        @Override public void halveDamageThisTurn(int player) {
            halveEffectDamageThisTurn(player);
            halvedAllDamage[player] = state.turnNumber();
        }

        @Override public void muteUntilOpenState(int player) { silentMutation = true; mutedPlayer = player; }

        @Override public void halveEffectDamageThisTurn(int player) { silentMutation = true; halvedEffectDamage[player] = state.turnNumber(); }
        @Override public void doubleNextDamageThisTurn(int player) {
            silentMutation = true;
            doubledNextCount[player] = doubledNextTurn[player] == state.turnNumber() ? doubledNextCount[player] + 1 : 1;
            doubledNextTurn[player] = state.turnNumber();
        }

        @Override public int effectDamageCountThisTurn(int player) {
            return effectDamageTurn == state.turnNumber() ? effectDamageCount[player] : 0;
        }

        @Override public void forbidTributeSummonThisTurn(CardInstance c) {
            if (c.zone() != ZoneType.MONSTER_ZONE) return;
            silentMutation = true;
            untributable.put(c.uid, new int[]{c.incarnation(), 1, state.turnNumber()});
        }

        @Override public void forbidTributeThisTurn(CardInstance c) {
            if (c.zone() != ZoneType.MONSTER_ZONE) return;
            silentMutation = true;
            untributable.put(c.uid, new int[]{c.incarnation(), 2, state.turnNumber()});
        }

        @Override public void whenDestroyed(CardInstance c, EffectParts.Resolution r) {
            if (c.zone() != ZoneType.MONSTER_ZONE) return;
            silentMutation = true;
            destructionWatches.add(new Object[]{c, c.incarnation(), source, controller, r});
        }

        @Override public void allowDiceRerollThisTurn() {
            silentMutation = true;
            diceRerollGranted[controller] = state.turnNumber();
        }

        @Override public boolean threatensTrapsOf(ChainLink link, int player) {
            if (link == null || link.effect().trapThreat() == null) return false;
            List<CardInstance> targets = link.targetUids().stream().map(state::card).filter(java.util.Objects::nonNull).toList();
            return link.effect().trapThreat().test(new Ctx(link.source(), link.controller(), targets), player);
        }
        @Override public boolean wouldInflictDamage(ChainLink link, int player) {
            if (link == null) return false;
            EffectDefinition e = link.effect();
            List<CardInstance> targets = link.targetUids().stream().map(state::card).filter(java.util.Objects::nonNull).toList();
            Ctx linkCtx = new Ctx(link.source(), link.controller(), targets);
            linkCtx.costValue = costValues.getOrDefault(link.number(), 0);
            if (e.damageThreat() != null && e.damageThreat().test(linkCtx, player)) return true;
            // un gain de LP devient des dommages sous Bad Reaction to Simochi
            return e.recoveryThreat() != null && e.recoveryThreat().test(linkCtx, player) && recoveryReversedFor(player);
        }

        @Override public void damageBecomesLp(ChainLink link) { silentMutation = true; damageToLpLinks.add(link.number()); }
        @Override public void swapPlayers(ChainLink link) { silentMutation = true; swappedLinks.add(link.number()); }
        private int swapped(int player) {
            return resolving != null && swappedLinks.contains(resolving.number()) ? DuelState.opponentOf(player) : player;
        }

        @Override public boolean affectsOnePlayer(ChainLink link) {
            EffectDefinition e = link.effect();
            Ctx linkCtx = new Ctx(link.source(), link.controller(), List.of());
            linkCtx.costValue = costValues.getOrDefault(link.number(), 0);
            int hit = 0;
            for (int p = 0; p < 2; p++)
                if (e.damageThreat() != null && e.damageThreat().test(linkCtx, p)
                        || e.recoveryThreat() != null && e.recoveryThreat().test(linkCtx, p)) hit++;
            return hit == 1 || hit == 0 && e.drawsCards();
        }

        @Override public void redirectDamage(ChainLink link, int player) { silentMutation = true; damageRedirects.put(link.number(), player); }

        @Override public void negateDamage(ChainLink link, int player) { silentMutation = true; damageNegations.merge(link.number(), player, (a, b) -> a.equals(b) ? a : -1); }
        @Override public void discardDrawsOf(ChainLink link) { silentMutation = true; drawDiscards.add(link.number()); }

        @Override public void forbidSummonsDuringNextTurnOf(int player) {
            silentMutation = true;
            summonLocks.add(new int[]{player, state.turnNumber(), -1});
        }

        @Override public void forbidSummonsOfLevel(int player, int minLevel, int turnNumber) {
            silentMutation = true;
            levelLocks.add(new int[]{player, turnNumber, minLevel});
        }

        @Override public int normalSummonCount(int player) { return normalSummonCount[player]; }
        @Override public void borrowPendulumScales(CardInstance a, CardInstance b) {
            silentMutation = true;
            borrowedScales[controller] = new int[]{state.turnNumber(), a.uid, a.incarnation(), b.uid, b.incarnation()};
        }
        @Override public boolean normalSummonedOutsideArchetypeThisTurn(int player, String archetype) {
            String prefix = player + ":" + state.turnNumber() + ":";
            return normalSummonNames.keySet().stream().anyMatch(k -> k.startsWith(prefix) && !k.substring(prefix.length()).contains(archetype));
        }
        @Override public int normalSummonsNamed(int player, String name) {
            return normalSummonNames.getOrDefault(player + ":" + state.turnNumber() + ":" + name, 0);
        }

        @Override public void whenDestroyedByBattle(CardInstance c, EffectParts.Resolution r) {
            if (c.zone() != ZoneType.MONSTER_ZONE) return;
            silentMutation = true;
            battleWatches.add(new Object[]{c, c.incarnation(), source, controller, r});
        }

        @Override public boolean attackTargetWasFaceDown() {
            if (pendingAttack == null || pendingAttack[1] == Action.DeclareAttack.DIRECT) return false;
            CardInstance t = state.card(pendingAttack[1]);
            return pendingAttack.length > 3 || (t != null && t.zone() == ZoneType.MONSTER_ZONE && !t.isFaceUp());
        }

        @Override public int rollDieFor(int player) {
            int value = recordedDie(player);
            events.add(new DuelEvent.DiceRolled(player, value));
            return value;
        }

        @Override public boolean wasWaterWhenItLeftTheField(CardInstance c) { return leftFieldWater.getOrDefault(c, false); }

        @Override public boolean wasWindWhenItLeftTheField(CardInstance c) { return leftFieldWind.getOrDefault(c, false); }

        @Override public MonsterRace raceWhenItLeftTheField(CardInstance c) { return leftFieldRace.getOrDefault(c, raceOf(c)); }


        @Override public void changeRaceWhileFaceUp(CardInstance c, MonsterRace race) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return;
            silentMutation = true;
            tempRaces.put(c.uid, new int[]{c.incarnation(), race.ordinal(), ++clock, Integer.MAX_VALUE});
        }

        @Override public void changeRaceUntilEndOfTurn(CardInstance c, MonsterRace race) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return;
            silentMutation = true;
            tempRaces.put(c.uid, new int[]{c.incarnation(), race.ordinal(), ++clock, state.turnNumber()});
        }

        @Override public List<CardInstance> turnCountHolders() { return turnCounts().stream().map(t -> (CardInstance) t[0]).toList(); }

        @Override public void advanceTurnCount(int index) {
            List<Object[]> all = turnCounts();
            if (index < 0 || index >= all.size()) return;
            silentMutation = true;
            ((Runnable) all.get(index)[1]).run();
        }

        @Override public void lockCardName(int player, String cardName) { silentMutation = true; lockedNames.add(player + ":" + cardName); }
        @Override public void lockCardNameForDuel(int player, String cardName) { silentMutation = true; duelLockedNames.add(player + ":" + cardName); }
        @Override public void lockCardNameForDuelExcept(String cardName, CardInstance except) {
            silentMutation = true;
            lockedExcept.add(new Object[]{cardName, except, except.incarnation()});
        }
        @Override public List<String> declaredCardNameOptions(ChainLink link) {
            return link == null ? List.of() : declaredNameLinks.getOrDefault(link.number(), List.of());
        }
        @Override public void redeclareCardName(ChainLink link, int option) {
            silentMutation = true;
            costValues.put(link.number(), option);
            events.add(new DuelEvent.Declared(link.controller(), declaredNameLinks.get(link.number()).get(option)));
        }
        @Override public boolean specialSummonedFromDeckThisTurn(int player) { return deckSummonTurn[player] == state.turnNumber(); }
        @Override public boolean summonRestricted(CardInstance c) { return summonBlocked(c, controller); }

        @Override public void keepOnFieldForOpponentTurns(CardInstance card, int opponentTurns) {
            if (card.zone().isOnField()) lingering.put(card.uid, opponentTurns);
        }
        @Override public void keepOnFieldWithCount(CardInstance card, int shownCount) {
            if (card.zone().isOnField()) lingering.put(card.uid, SCRIPT_HELD + shownCount);
        }
        @Override public int overlayCount(CardInstance xyz) { return xyz.overlayUnits().size(); }

        @Override public void detachMaterial(CardInstance unit) {
            if (unit.zone() != ZoneType.OVERLAY) return;
            if (activationCost && source.overlayUnits().contains(unit)) detachingCost = true;    // Heraldry Record
            moveCard(unit, ZoneType.GRAVEYARD, -1);
            costSent(unit);
        }
        @Override public boolean moveMaterial(CardInstance xyz, CardInstance unit) {
            if (xyz.zone() != ZoneType.MONSTER_ZONE || unit.zone() != ZoneType.OVERLAY || xyz.overlayUnits().contains(unit)) return false;
            silentMutation = true;
            state.moveCard(unit, ZoneType.OVERLAY, xyz.controller(), xyz.uid);
            events.add(new DuelEvent.CardMoved(unit.uid, ZoneType.OVERLAY, ZoneType.OVERLAY));
            return true;
        }
        @Override public boolean attachMaterial(CardInstance card, CardInstance xyz) {
            if (shielded(card)) return false;
            if (xyz.zone() != ZoneType.MONSTER_ZONE || !xyz.data.monster().isXyz()) return false;
            ZoneType from = card.zone();
            if (from.isOnField()) onLeaveField(card);
            state.moveCard(card, ZoneType.OVERLAY, xyz.controller(), xyz.uid);
            events.add(new DuelEvent.CardMoved(card.uid, from, ZoneType.OVERLAY));
            return true;
        }

        @Override public boolean detachMaterials(CardInstance xyz, int count) {
            List<CardInstance> units = xyz.overlayUnits();
            if (xyz.zone() != ZoneType.MONSTER_ZONE || units.size() < count) return false;
            List<CardInstance> chosen = units.size() == count ? List.copyOf(units)          // le joueur choisit lesquels
                    : select("ygocraft.select.detach_effect", units, count, count);
            if (activationCost && xyz == source) detachingCost = true;
            for (CardInstance unit : chosen) {
                moveCard(unit, ZoneType.GRAVEYARD, -1);
                costSent(unit);
            }
            return true;
        }
        @Override public void allowNormalSummonsThisTurn(int total) {
            silentMutation = true;
            PlayerState ps = state.player(controller);
            int used = ps.normalSummonUsed() ? 1 : 0;
            extraNormalTurn[controller] = state.turnNumber();
            extraNormal[controller] = Math.max(0, total - used - 1);
            ps.setNormalSummonUsed(used >= total);
        }

        @Override public boolean fusionSummonFromEitherField(CardInstance fusion, List<CardInstance> materials) {
            if (fusion.zone() != ZoneType.EXTRA_DECK || fusion.owner != controller || prohibited(fusion)
                    || noPolymerization(fusion) || materials.isEmpty() || new HashSet<>(materials).size() != materials.size()
                    || materials.stream().anyMatch(m -> !m.data.isMonster() || m.zone() != ZoneType.MONSTER_ZONE)
                    || !com.ygocraft.engine.summon.MaterialRules.fusion(fusion.data, materials.stream().map(this::materialData).toList())) return false;
            return procedureSummon(fusion, materials, SummonType.FUSION);
        }

        @Override public boolean fusionSummonHandOrEitherField(CardInstance fusion, List<CardInstance> materials) {
            if (fusion.zone() != ZoneType.EXTRA_DECK || fusion.owner != controller || prohibited(fusion)
                    || noPolymerization(fusion) || materials.isEmpty() || new HashSet<>(materials).size() != materials.size()
                    || materials.stream().anyMatch(m -> !m.data.isMonster() || !(m.zone() == ZoneType.MONSTER_ZONE
                    && (m.controller() == controller || m.isFaceUp()) || m.zone() == ZoneType.HAND && m.controller() == controller))
                    || !com.ygocraft.engine.summon.MaterialRules.fusion(fusion.data, materials.stream().map(this::materialData).toList())) return false;
            return procedureSummon(fusion, materials, SummonType.FUSION);
        }

        private boolean fieldOnlyFusion;
        @Override public boolean fusionSummonFromField(CardInstance fusion, List<CardInstance> materials) {
            if (materials.stream().anyMatch(m -> m.zone() != ZoneType.MONSTER_ZONE)) return false;
            fieldOnlyFusion = true;
            try { return fusionSummon(fusion, materials); } finally { fieldOnlyFusion = false; }
        }

        private boolean exactFusion;
        @Override public boolean fusionSummonExact(CardInstance fusion, List<CardInstance> materials) {
            exactFusion = true;
            try { return fusionSummon(fusion, materials); } finally { exactFusion = false; }
        }
        @Override public boolean fusionSummonBanishingExact(CardInstance fusion, List<CardInstance> materials) {
            exactFusion = true;
            try { return fusionSummonBanishing(fusion, materials); } finally { exactFusion = false; }
        }
        @Override public void lendFusionMaterials(Collection<CardInstance> lent) { fusionExtra = lent; }

        @Override public boolean fusionSummon(CardInstance fusion, List<CardInstance> materials) {
            if (fusion.zone() != ZoneType.EXTRA_DECK || fusion.owner != controller || prohibited(fusion)) return false;
            if (noPolymerization(fusion)) return false;   // « (You do not use "Polymerization".) » : XYZ-Dragon Cannon…
            if (!materialsUsable(materials, true)) return false;
            if (!com.ygocraft.engine.summon.MaterialRules.fusion(fusion.data, materials.stream().map(this::materialData).toList()))
                return false;
            return procedureSummon(fusion, moreMaterials(fusion, materials, false), SummonType.FUSION);
        }

        /** « 1+ monstres Machine » (Chimeratech Overdragon) : après les 2 premiers Matériels, le joueur en ajoute autant qu'il veut. */
        private List<CardInstance> moreMaterials(CardInstance fusion, List<CardInstance> chosen, boolean graveyard) {
            if (exactFusion || !com.ygocraft.engine.summon.MaterialRules.openEnded(fusion.data)) return chosen;
            List<CardInstance> pool = new ArrayList<>(state.player(controller).monsters());
            if (fieldOnlyFusion) { /* Flash Fusion : rien d'autre */ }
            else if (!graveyard) pool.addAll(state.player(controller).hand());
            else if (canBanishFromGraveyard(controller)) pool.addAll(state.player(controller).graveyard());
            pool.removeIf(c -> c == source || chosen.contains(c) || !c.data.isMonster()
                    || !com.ygocraft.engine.summon.MaterialRules.extraMaterial(fusion.data, materialData(c)));
            if (pool.isEmpty()) return chosen;
            List<CardInstance> all = new ArrayList<>(chosen);
            all.addAll(select("ygocraft.select.more_materials", pool, 0, pool.size()));
            return all;
        }

        @Override public boolean darkFusionSummon(CardInstance fusion, List<CardInstance> materials, ZoneType materialsTo) {
            if (fusion.zone() != ZoneType.EXTRA_DECK || fusion.owner != controller || prohibited(fusion)
                    || !com.ygocraft.engine.summon.MaterialRules.darkOnly(fusion.data) || materials.isEmpty()
                    || new HashSet<>(materials).size() != materials.size()
                    || !com.ygocraft.engine.summon.MaterialRules.fusion(fusion.data, materials.stream().map(this::materialData).toList())) return false;
            for (CardInstance m : materials) {
                boolean ok = m.zone() == ZoneType.MONSTER_ZONE && m.controller() == controller || m.zone() == ZoneType.HAND && m.controller() == controller
                        || m.zone() == ZoneType.GRAVEYARD && m.owner == controller && materialsTo == ZoneType.BANISHED && canBanishFromGraveyard(controller);
                if (!m.data.isMonster() || !ok) return false;
            }
            darkFusion = true;
            try {
                return procedureSummon(fusion, materials, SummonType.FUSION, materialsTo);
            } finally {
                darkFusion = false;
            }
        }
        private boolean darkFusion;

        @Override public boolean fusionSummonWithSent(CardInstance fusion, List<CardInstance> sent) {
            if (fusion.zone() != ZoneType.EXTRA_DECK || fusion.owner != controller || prohibited(fusion) || noPolymerization(fusion)
                    || !procedureSummon(fusion, List.of(), SummonType.FUSION)) return false;
            fusions.put(fusion.uid, new Object[]{fusion.incarnation(), sent.stream().map(m -> m.uid).toList()});
            return true;
        }

        @Override public int fusionMaterialCount(CardInstance fusion) { return DuelEngine.this.fusionMaterialCount(fusion); }

        @Override public boolean ritualSummon(CardInstance ritual, List<CardInstance> tributes, boolean exactLevels) {
            if (ritual.zone() != ZoneType.HAND || ritual.controller() != controller || tributes.contains(ritual) || prohibited(ritual) || !ritualAllowed(ritual)) return false;
            List<CardInstance> grave = tributes.stream().filter(t -> t.zone() == ZoneType.GRAVEYARD).toList();
            if (!graveRitualTributes().containsAll(grave.stream().filter(t -> !ritualFromGraveyard(t, controller)).toList())) return false;
            if (grave.stream().anyMatch(t -> !ritualFromGraveyardFor(t, ritual))) return false;
            List<CardInstance> own = tributes.stream().filter(t -> t != borrowedTribute() && !grave.contains(t)).toList();
            if (ritualAnywhere) own = own.stream().filter(t -> !(t.zone() == ZoneType.MONSTER_ZONE && t.isFaceUp())).toList();
            if (!own.isEmpty() && !materialsUsable(own, true) || tributes.stream().anyMatch(t -> !grave.contains(t) && cannotBeTributed(t, false))
                    || new HashSet<>(tributes).size() != tributes.size()) return false;
            if (tributes.stream().anyMatch(t -> com.ygocraft.engine.summon.MaterialRules.ritualForbids(ritual.data, t.data, effectiveLevel(t)))) return false;
            if (com.ygocraft.engine.summon.MaterialRules.ritualThreeTypes(ritual.data)) { if (!threeTypes(tributes)) return false; }
            else if (!(tributes.size() == 1 && ritualAlone(tributes.getFirst(), ritual))
                    && !com.ygocraft.engine.summon.MaterialRules.ritual(ritual.data, tributes.stream().map(m -> m.data).toList(), exactLevels,
                    effectiveLevel(ritual), tributes.stream().map(DuelEngine.this::effectiveLevel).toList()))
                return false;
            if (!procedureSummon(ritual, tributes, SummonType.RITUAL)) return false;
            djinnMarks(ritual, tributes);
            return true;
        }

        private void djinnMarks(CardInstance ritual, List<CardInstance> tributes) {
            // le verrou d'Invocation Spéciale est celui du Djinn Releaser, pas celui du Demolisher ni des monstres « Rituel depuis le Cimetière »
            if (tributes.stream().anyMatch(t -> hasOwnRule(t, EffectParts.RestrictionKind.RITUAL_TRIBUTE_FROM_GRAVEYARD)
                    && !hasOwnRule(t, EffectParts.RestrictionKind.RITUAL_SHIELD_FROM_OTHER_PLAYER))) setCardCounter(ritual, "djinn_lock", controller + 1);
            if (tributes.stream().anyMatch(t -> hasOwnRule(t, EffectParts.RestrictionKind.RITUAL_SHIELD_FROM_OTHER_PLAYER)))
                setCardCounter(ritual, "djinn_shield", controller + 1);
        }

        /** « using 3 monsters you control with different Types » (Nekroz of Sophia). */
        private boolean threeTypes(List<CardInstance> m) {
            return m.size() == 3 && m.stream().allMatch(c -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == controller)
                    && m.stream().map(this::race).distinct().count() == 3;
        }

        @Override public boolean ritualSummonAll(List<CardInstance> rituals, List<CardInstance> materials) {
            if (rituals.isEmpty() || new HashSet<>(rituals).size() != rituals.size() || new HashSet<>(materials).size() != materials.size()) return false;
            if (rituals.stream().anyMatch(r -> com.ygocraft.engine.summon.MaterialRules.ritualThreeTypes(r.data))
                    && (rituals.size() != 1 || rituals.getFirst().zone() != ZoneType.HAND || !threeTypes(materials))) return false;   // « from your hand »
            for (CardInstance r : rituals)
                if (r.zone() != ZoneType.HAND && r.zone() != ZoneType.GRAVEYARD || r.controller() != controller || materials.contains(r)
                        || prohibited(r) || !ritualAllowed(r) || materials.stream().anyMatch(m ->
                        com.ygocraft.engine.summon.MaterialRules.ritualForbids(r.data, m.data, effectiveLevel(m)))) return false;
            List<CardInstance> own = materials.stream().filter(m -> (m.zone() == ZoneType.HAND || m.zone() == ZoneType.MONSTER_ZONE) && m != borrowedTribute()).toList();
            if (!own.isEmpty() && !materialsUsable(own, true) || materials.stream().anyMatch(m -> m.zone() != ZoneType.GRAVEYARD
                    && m.zone() != ZoneType.EXTRA_DECK && cannotBeTributed(m, false))) return false;
            if (materials.stream().anyMatch(m -> m.zone() == ZoneType.GRAVEYARD) && !canBanishFromGraveyard(controller)) return false;
            PlayerState mine = state.player(controller);
            long freed = materials.stream().filter(m -> m.zone() == ZoneType.MONSTER_ZONE && m.controller() == controller && m.sequence() < PlayerState.MONSTER_ZONES).count();
            long free = java.util.stream.IntStream.range(0, PlayerState.MONSTER_ZONES).filter(mine::monsterZoneUsable).count() + freed;
            if (free < rituals.size() || !mine.roomForMonster((int) freed - rituals.size() + 1)) return false;
            if (!procedureSummon(rituals.getFirst(), materials, SummonType.RITUAL)) return false;
            for (CardInstance r : rituals.subList(1, rituals.size())) {
                if (procedureSummon(r, List.of(), SummonType.RITUAL)) ritualCounts.put(r.uid, new int[]{r.incarnation(), materials.size()});
            }
            for (CardInstance r : rituals) if (r.zone() == ZoneType.MONSTER_ZONE) djinnMarks(r, materials);
            return true;
        }

        @Override public boolean ritualSummonWithoutTributes(CardInstance ritual) {
            if (ritual.zone() != ZoneType.HAND || ritual.controller() != controller || prohibited(ritual) || !ritualAllowed(ritual)) return false;
            return procedureSummon(ritual, List.of(), SummonType.RITUAL);
        }

        private boolean ritualAnywhere;

        @Override public boolean ritualSummonFromEitherField(CardInstance ritual, List<CardInstance> tributes) {
            if (tributes.stream().anyMatch(t -> t.zone() != ZoneType.MONSTER_ZONE || !t.isFaceUp())) return false;
            ritualAnywhere = true;
            try { return ritualSummon(ritual, tributes, true); } finally { ritualAnywhere = false; }
        }

        @Override public List<CardInstance> graveRitualTributes() {
            if (!canBanishFromGraveyard(controller) || banishForbidden(controller)) return List.of();
            return state.player(controller).graveyard().stream()
                    .filter(c -> c.data.isMonster() && hasOwnRule(c, EffectParts.RestrictionKind.RITUAL_TRIBUTE_FROM_GRAVEYARD)).toList();
        }

        @Override public void allowExtraTributeSummon() { silentMutation = true; extraTributeTurn[controller] = state.turnNumber(); }

        @Override public void allowOpponentTributeThisTurn() { silentMutation = true; stormTurn[controller] = state.turnNumber(); }

        @Override public boolean sentFromDeckByMonsterEffect(CardInstance c) {
            Integer v = deckByMonster.get(c.uid);
            return v != null && v == c.incarnation() && c.zone() == ZoneType.GRAVEYARD;
        }

        private void deckSent(CardInstance c) {
            if (source.data.isMonster()) deckByMonster.put(c.uid, c.incarnation());
            else deckByMonster.remove(c.uid);
        }
        @Override public boolean extraTributeSummonGained() { return extraTributeGranted[controller] == state.turnNumber(); }

        @Override public void grantExtraTributeSummon() {
            silentMutation = true;
            extraTributeGranted[controller] = state.turnNumber();
        }

        @SuppressWarnings("unchecked")
        @Override public void allowExtraNormalSummon(java.util.function.Predicate<CardInstance> which) {
            silentMutation = true;
            java.util.function.Predicate<CardInstance> all = which;
            if (extraNamed[controller] instanceof Object[] x && (int) x[0] == state.turnNumber())
                all = ((java.util.function.Predicate<CardInstance>) x[1]).or(which);
            extraNamed[controller] = new Object[]{state.turnNumber(), all};
        }

        @Override public boolean destroyedByEffectThisTurn(CardInstance c) {
            int[] d = effectDestroyed.get(c.uid);
            return d != null && d[0] == c.incarnation() && d[1] == state.turnNumber() && c.zone() == ZoneType.GRAVEYARD;
        }

        @Override public boolean destroyedOpponentSynchroThisTurn() { return synchroKills.contains(state.turnNumber() + ":" + controller); }

        @Override public boolean ritualAllowed(CardInstance ritual) {
            return !hasOwnRule(ritual, EffectParts.RestrictionKind.RITUAL_ONLY_BY) || ownRuleAllows(ritual, EffectParts.RestrictionKind.RITUAL_ONLY_BY, source);
        }

        @Override public boolean ritualAlone(CardInstance tribute, CardInstance ritual) {
            return ownRuleAllows(tribute, EffectParts.RestrictionKind.RITUAL_WHOLE_TRIBUTE, ritual);
        }

        /** Matériels distincts, monstres, dans la main ou sur le terrain (zone Monstre) du contrôleur. */
        @Override public boolean chainMaterial() {
            for (Object[] f : floatingRestrictions)
                if (f[1] == EffectParts.RestrictionKind.CHAIN_MATERIAL && (int) f[4] == controller && (int) f[0] >= state.turnNumber()) return true;
            return false;
        }

        /** Un monstre interdit de Fusion garde ses données plus la mention que {@code MaterialRules} refuse. */
        @Override public CardData materialData(CardInstance c) {
            CardData d = EffectContext.super.materialData(c);
            if (c.isDormantGemini() && d.monster() != null && (c.zone() == ZoneType.MONSTER_ZONE || c.zone() == ZoneType.GRAVEYARD))   // Gemini : Monstre Normal sur le Terrain / au Cimetière seulement
                d = new CardData(d.id(), d.name(), d.kind(), d.monster().withFrame(com.ygocraft.engine.card.MonsterFrame.NORMAL),
                        d.spellType(), d.trapType(), d.text(), d.art());
            if (c.isTrapMonster() && c.zone() == ZoneType.MONSTER_ZONE && d.text().contains("substitute this monster for 1 Fusion Material that lists an Attribute"))
                d = new CardData(d.id(), d.name(), d.kind(), d.monster(), d.spellType(), d.trapType(),
                        d.text() + "\n" + com.ygocraft.engine.summon.MaterialRules.ANY_ATTRIBUTE, d.art());
            if (c.zone() == ZoneType.MONSTER_ZONE && d.monster() != null && cardCounter(c, TREATED_AS_FRIGHTFUR) > 0)   // Designer Frightfur
                d = new CardData(d.id(), d.name(), d.kind(), d.monster(), d.spellType(), d.trapType(),
                        d.text() + "\nThis card is always treated as a \"Frightfur\" card.", d.art());
            return !c.zone().isOnField() || !restricted(c, EffectParts.RestrictionKind.CANNOT_BE_FUSION_MATERIAL) ? d
                    : new CardData(d.id(), d.name(), d.kind(), d.monster(), d.spellType(), d.trapType(),
                    d.text() + "\nCannot be used as Fusion Material.", d.art());
        }

        private boolean materialsUsable(List<CardInstance> materials, boolean handAllowed) {
            if (materials.isEmpty() || new HashSet<>(materials).size() != materials.size()) return false;
            for (CardInstance m : materials) {
                if (!m.data.isMonster()) return false;
                boolean onField = m.zone() == ZoneType.MONSTER_ZONE && m.controller() == controller;
                boolean inHand = handAllowed && m.zone() == ZoneType.HAND && m.controller() == controller;
                boolean chained = handAllowed && m.owner == controller && (m.zone() == ZoneType.DECK && chainMaterial()
                        || m.zone() == ZoneType.GRAVEYARD && (chainMaterial() || machineFusionSupport()));
                if (!onField && !inHand && !chained && !fusionExtra.contains(m)) return false;
            }
            return true;
        }

        /** Matériels au Cimetière, puis Invocation Spéciale « correcte » (zone libérée par les matériels si besoin). */
        private boolean procedureSummon(CardInstance monster, List<CardInstance> materials, SummonType type) {
            return procedureSummon(monster, materials, type, ZoneType.GRAVEYARD);
        }

        private boolean procedureSummon(CardInstance monster, List<CardInstance> materials, SummonType type, ZoneType materialsTo) {
            if (type == SummonType.FUSION) leavingMaterials = materials;
            boolean blocked;
            try {
                blocked = summonForbidden(true, controller) || summonBlocked(monster, controller) || warlordsForbid(monster, controller);
            } finally {
                leavingMaterials = List.of();
            }
            if (blocked) return false;
            if (uniqueCopyControlled(monster, controller)) return false;          // « You can only control 1 … »
            if (type == SummonType.FUSION && ruleActive(EffectParts.RestrictionKind.NO_FUSION_SUMMONS)) return false;   // Non-Fusion Area
            if (type == SummonType.SYNCHRO && ruleActive(EffectParts.RestrictionKind.NO_SYNCHRO_SUMMONS)) return false;   // Discord
            if ((type == SummonType.SYNCHRO || type == SummonType.XYZ) && state.turnNumber() <= noSynchroXyzUntil) return false;
            if (type == SummonType.XYZ && xyzBarred(controller)) return false;                       // Flying "C"
            if (type == SummonType.FUSION && !darkFusion && com.ygocraft.engine.summon.MaterialRules.darkOnly(monster.data)) return false;
            if (monster.zone() == ZoneType.HAND && !canPayHandTax(controller, monster, true)) return false;  // Chain Energy (Rituel depuis la main)
            if (monster.zone() == ZoneType.HAND) payHandTax(controller, monster, true);
            PlayerState ps = state.player(controller);
            boolean fromExtra = monster.zone() == ZoneType.EXTRA_DECK;
            boolean freesZone = materials.stream().anyMatch(m -> m.zone() == ZoneType.MONSTER_ZONE && m.controller() == controller);
            boolean roomNow = fromExtra
                    ? !com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, controller, monster.data, false).isEmpty()
                    : ps.freeMonsterZone() >= 0;
            if (!roomNow && !freesZone || materialsTo == ZoneType.BANISHED && noBanishing()) return false;
            if (type == SummonType.RITUAL) for (CardInstance m : materials) {
                if (m.zone() == ZoneType.EXTRA_DECK) continue;             // envoyé au Cimetière, pas Sacrifié (Nekroz Kaleidoscope)
                recordTribute(m, controller);
                if (m.zone() != ZoneType.GRAVEYARD) events.add(new DuelEvent.TributedByEffect(m.uid));
            }
            // lu avant que les Matériels quittent le Terrain (Rune-Eyes Pendulum Dragon)
            boolean pendulumMaterial = type == SummonType.FUSION && materials.stream().anyMatch(m -> m.zone() == ZoneType.MONSTER_ZONE && wasPendulumSummoned(m));
            if (type == SummonType.RITUAL && ruleActive(EffectParts.RestrictionKind.RITUAL_TRIBUTES_TO_DECK)) {     // Samsara
                for (CardInstance m : materials) if (m.zone() == ZoneType.EXTRA_DECK) moveCard(m, ZoneType.GRAVEYARD, -1);
                else if (m.data.isExtraDeck()) moveCard(m, ZoneType.EXTRA_DECK, -1); else sendToDeckBottom(m);
                shuffleDeck(0);
                shuffleDeck(1);
            } else for (CardInstance m : materials) {
                ruleMaterials = type != SummonType.FUSION && type != SummonType.RITUAL;
                moveCard(m, (type == SummonType.RITUAL || banishGraveMaterials) && m.zone() == ZoneType.GRAVEYARD ? ZoneType.BANISHED : materialsTo, -1);
                ruleMaterials = false;
                if (type == SummonType.RITUAL && m.zone() == ZoneType.GRAVEYARD)       // Ascending Soul, Dawn of the Herald
                    tributedFor.put(m.uid, new int[]{m.incarnation(), monster.uid});
            }
            // depuis l'Extra Deck : zones de la Master Rule 5 (principale de préférence, sinon zone Monstre Extra)
            int zone;
            if (fromExtra) {
                List<Integer> allowed = com.ygocraft.engine.summon.ExtraDeckZones.allowed(state, controller, monster.data, false);
                zone = allowed.isEmpty() ? -1 : allowed.getFirst();
            } else zone = ps.freeMonsterZone();
            if (zone < 0) return false;                     // impossible ici : vérifié plus haut (matériels libérant une zone)
            moveCard(monster, ZoneType.MONSTER_ZONE, zone, controller);
            monster.setPosition(BattlePosition.FACE_UP_ATTACK);
            monster.setTurnPlaced(state.turnNumber());
            monster.markSummonedThisTurn();
            monster.markProperlySummoned();
            if (type == SummonType.FUSION) {
                for (CardInstance m : materials) if (m.zone() == ZoneType.GRAVEYARD) fusionMaterials.put(m.uid, m.incarnation());
                fusions.put(monster.uid, new Object[]{monster.incarnation(), materials.stream().map(m -> m.uid).toList()});
                if (pendulumMaterial) pendulumFusions.put(monster.uid, monster.incarnation());
            }
            noteSummonKind(monster, type);
            noteMaterials(monster, materials.stream().map(m -> m.data).toList());
            events.add(new DuelEvent.Summoned(monster.uid, controller, type));
            if (type == SummonType.RITUAL) ritualCounts.put(monster.uid, new int[]{monster.incarnation(), materials.size()});
            if (type == SummonType.RITUAL)
                for (CardInstance m : materials)
                    if (m.zone() == ZoneType.BANISHED && hasOwnRule(m, EffectParts.RestrictionKind.RITUAL_FROM_GRAVEYARD))
                        for (EffectDefinition e : effectsOf(m))
                            if (e.key().equals("ritual_used")) e.resolution().resolve(new Ctx(m, controller, List.of(monster)));
            if (type == SummonType.RITUAL)                                   // « a … monster Ritual Summoned using this card gains … »
                for (CardInstance m : materials)
                    for (EffectDefinition e : effectsOf(m))
                        if (e.key().equals("ritual_material")) e.resolution().resolve(new Ctx(m, controller, List.of(monster)));
            return true;
        }

        @Override public int ritualTributeCount(CardInstance ritual) {
            int[] n = ritualCounts.get(ritual.uid);
            return n != null && n[0] == ritual.incarnation() ? n[1] : 0;
        }

        @Override public List<CardInstance> ritualGraveyardMaterials() {
            return state.player(controller).graveyard().stream().filter(m -> ritualFromGraveyard(m, controller)).toList();
        }

        @Override public List<CardInstance> ritualGraveyardMaterials(CardInstance ritual) {
            return ritualGraveyardMaterials().stream().filter(m -> ritualFromGraveyardFor(m, ritual)).toList();
        }

        /** Effet « ritual_for » d'une carte du Cimetière : les seuls Rituels qu'elle peut aider (Arisen Gaia). */
        private boolean ritualFromGraveyardFor(CardInstance m, CardInstance ritual) {
            for (EffectDefinition e : effectsOf(m))
                if (e.key().equals("ritual_for") && !e.restriction().affected().test(new Ctx(m, m.owner, List.of()), ritual)) return false;
            return true;
        }

        private boolean ritualFromGraveyard(CardInstance m, int player) {
            return m.zone() == ZoneType.GRAVEYARD && m.owner == player && canBanishFromGraveyard()
                    && hasOwnRule(m, EffectParts.RestrictionKind.RITUAL_FROM_GRAVEYARD);
        }

        @Override public boolean isEffectMonster(CardInstance c) {
            if (!c.data.isMonster() || c.isDormantGemini()) return false;
            if (c.data.text().contains("treated as a Normal Monster while in your hand") && c.zone() == ZoneType.HAND) return false;   // Simorgh
            return switch (c.data.monster().frame()) {
                case NORMAL -> false;
                case FUSION, RITUAL -> scripts.has(c.data.id());        // Fusion/Rituel : à effet seulement s'ils en ont un
                default -> true;
            };
        }

        @Override public boolean canBeSpecialSummonedBy(CardInstance c, int player, BattlePosition pos) {
            return !summonForbidden(true, player) && new Ctx(source, player, List.of()).canBeSpecialSummoned(c, pos);
        }

        @Override public boolean canBeSpecialSummoned(CardInstance c, BattlePosition pos) {
            if (inPendulumZone(c) && c.data != c.printedCard()) {          // Échelle : jugée comme le monstre qu'elle sera (Mufflerlion)
                var scale = c.data;
                c.data = c.printedCard();
                try { return canBeSpecialSummoned(c, pos); } finally { c.data = scale; }
            }
            // Extra Deck, Rituel ou « Cannot be Normal Summoned » : doit d'abord avoir été Invoqué correctement
            boolean needsProcedure = c.data.isExtraDeck() || (c.data.isMonster() && (c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.RITUAL
                    || cannotNormalSummon(c.data) && !hasOwnRule(c, EffectParts.RestrictionKind.FREELY_SPECIAL_SUMMONABLE)));
            if (c.zone() == ZoneType.HAND && !canPayHandTax(c.controller(), c, true)) return false;   // Chain Energy, Queen of Thorns
            if (source != c && source.data.isMonster() && hasOwnRule(c, EffectParts.RestrictionKind.NOT_SPECIAL_SUMMONED_BY_MONSTER_EFFECTS)) return false;
            if (c.data.isMonster() && uniqueCopyControlled(c, controller)) return false;           // Gravekeeper's Chief
            if (c.zone() == ZoneType.DECK && ruleActive(EffectParts.RestrictionKind.DECK_LOCKED)) return false;    // Deck Lockdown
            if (c.zone() == ZoneType.DECK && c.data.isMonster() && hasOwnRule(c, EffectParts.RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_DECK)) return false;
            if (c.zone() == ZoneType.HAND && c.data.isMonster() && hasOwnRule(c, EffectParts.RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_HAND)) return false;
            if (c.data.isMonster() && properSummonInProgress != c && !specialSummonConditionMet(c, controller)) return false;     // Guardians
            if (pos.isFaceUp() && warlordsForbid(c, controller)) return false;                     // Rivalry of Warlords
            if (c.data.isMonster() && properSummonInProgress != c && hasOwnRule(c, EffectParts.RestrictionKind.FUSION_OR_PROCEDURE_ONLY)) return false;
            if (c.data.isMonster() && properSummonInProgress != c && hasOwnRule(c, EffectParts.RestrictionKind.SPECIAL_SUMMONED_ONLY_BY)
                    && !(source != c && ownRuleAllows(c, EffectParts.RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, source))) return false;   // White Dragon Ninja
            if (c.data.isMonster() && hasOwnRule(c, EffectParts.RestrictionKind.SPECIAL_SUMMONED_ONLY_BY_PENDULUM)
                    && !pendulumSummoning) return false;                                                   // Mayosenju Daibak
            if (c.data.isMonster() && hasOwnRule(c, EffectParts.RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY)
                    && properSummonInProgress != c) return false;                                          // Fushioh Richie
            if (c.data.isMonster() && (ownRuleAllows(c, EffectParts.RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, c) && properSummonInProgress != c       // Spirit ; filtre : Evil HERO, Alexander
                    || (c.zone() == ZoneType.GRAVEYARD && (hasOwnRule(c, EffectParts.RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_GRAVEYARD)
                    || (hasOwnRule(c, EffectParts.RestrictionKind.SPECIAL_SUMMON_FROM_GRAVEYARD_TRIBUTES_DRAGON)
                    && dragonsToTribute(controller).isEmpty())))
                    || (hasOwnRule(c, EffectParts.RestrictionKind.NOT_REVIVED_THE_TURN_SENT) && sentToGraveyardThisTurn(c)))) return false;
            summonQuery = source;
            boolean forbidden = summonForbidden(true, controller) || summonBlocked(c, controller);
            summonQuery = null;
            return c.data.isMonster() && !prohibited(c) && !onlySynchroBan(controller) && !forbidden && (!needsProcedure || c.properlySummoned()
                    // Odd-Eyes Rebellion : par Pendule depuis l'Extra Deck même sans avoir été Invoqué par Xyz
                    || pendulumSummoning && c.zone() == ZoneType.EXTRA_DECK && hasOwnRule(c, EffectParts.RestrictionKind.PENDULUM_SUMMONS_AS_LEVEL_7));
        }

        /** Tyrant Dragon : Dragons que ce joueur peut Sacrifier (aucun sous Mask of Restrict). */
        private List<CardInstance> dragonsToTribute(int player) {
            if (ruleActive(EffectParts.RestrictionKind.NO_TRIBUTES)) return List.of();
            return state.player(player).monsters().stream().filter(m -> (m.isFaceUp() ? raceOf(m) : m.data.monster().race())
                    == MonsterRace.DRAGON).toList();
        }

        @Override public void countAsSummonedByEffectOf(CardInstance monster, CardInstance by) {
            effectSummoners.put(monster.uid, new Object[]{monster.incarnation(), by});
        }

        @Override public CardInstance specialSummonedByEffectOf(CardInstance c) {
            Object[] v = effectSummoners.get(c.uid);
            return v != null && (int) v[0] == c.incarnation() ? (CardInstance) v[1] : null;
        }

        @Override public boolean specialSummonProperly(CardInstance c, int ctrl, BattlePosition pos) {
            c.markProperlySummoned();
            properSummonInProgress = c;
            try {
                return specialSummon(c, ctrl, pos);
            } finally {
                properSummonInProgress = null;
            }
        }

        @Override public boolean canBeSpecialSummonedProperly(CardInstance c) {
            properSummonInProgress = c;
            boolean marked = c.properlySummoned();
            try {
                if (!marked) c.markProperlySummoned();
                return canBeSpecialSummoned(c);
            } finally {
                properSummonInProgress = null;
                if (!marked) c.clearProperlySummoned();
            }
        }

        @Override public boolean canBeSpecialSummonedIgnoringConditions(CardInstance c) {
            boolean marked = c.properlySummoned();
            properSummonInProgress = c;
            try {
                if (!marked) c.markProperlySummoned();
                return canBeSpecialSummoned(c, BattlePosition.FACE_UP_ATTACK);
            } finally {
                properSummonInProgress = null;
                if (!marked) c.clearProperlySummoned();
            }
        }

        @Override public boolean specialSummonIgnoringConditions(CardInstance c, int ctrl, BattlePosition pos) {
            boolean marked = c.properlySummoned();
            properSummonInProgress = c;
            try {
                if (!marked) c.markProperlySummoned();
                return specialSummon(c, ctrl, pos);
            } finally {
                properSummonInProgress = null;
                if (!marked) c.clearProperlySummoned();
            }
        }

        @Override public int tributesForSummon(CardInstance c) { return cardCounter(c, TRIBUTES_KEY); }
        @Override public void renameThisTurn(CardInstance c, String name) { c.setNameOverride(name); }

        @Override public boolean activatedOnNormalSummon(com.ygocraft.engine.chain.ChainLink link) { return normalSummonLinks.contains(link.number()); }

        @Override public int banishedForSummon(CardInstance c) { return cardCounter(c, BANISHED_KEY); }

        @Override public BattlePosition battleDestructionPosition(CardInstance c) {
            int[] g = battleGraves.get(c.uid);
            return g == null || c.zone() != ZoneType.GRAVEYARD || g[0] != c.incarnation() ? null : BattlePosition.values()[g[1]];
        }

        @Override public void shuffleFaceDownMonsters(int player) {
            List<CardInstance> hidden = new ArrayList<>();
            List<Integer> zones = new ArrayList<>();
            for (CardInstance m : state.player(player).monsters())
                if (m.sequence() < PlayerState.MONSTER_ZONES && m.position() == BattlePosition.FACE_DOWN_DEFENSE) {
                    hidden.add(m);
                    zones.add(m.sequence());
                }
            if (hidden.size() < 2) return;
            silentMutation = true;
            for (int i = zones.size() - 1; i > 0; i--) java.util.Collections.swap(zones, i, rng.nextInt(i + 1));
            boolean attacked = pendingAttack != null && hidden.stream().anyMatch(m -> m.uid == pendingAttack[1]);
            CardInstance target = attacked ? state.card(pendingAttack[1]) : null;
            state.shuffleFaceDown(hidden, zones);              // nouveaux identifiants : l'adversaire ne peut pas suivre
            if (target != null) pendingAttack[1] = target.uid;
        }

        @Override public void summonedInPosition(CardInstance c, BattlePosition pos) {
            if (c.zone() == ZoneType.MONSTER_ZONE && c.turnPlaced() == state.turnNumber() && (pos.isFaceUp() || !faceDownForbidden()))
                c.setPosition(pos);
        }

        private CardInstance preparedTribute;                  // Tyrant Dragon : Dragon choisi d'avance (prepareSpecialSummon)

        @Override public void prepareSpecialSummon(CardInstance c, int ctrl) {
            if (c.zone() != ZoneType.GRAVEYARD || !hasOwnRule(c, EffectParts.RestrictionKind.SPECIAL_SUMMON_FROM_GRAVEYARD_TRIBUTES_DRAGON)) return;
            List<CardInstance> dragons = dragonsToTribute(ctrl);
            if (dragons.size() > 1) preparedTribute = select(ctrl, "ygocraft.select.tyrant_tribute", dragons, 1, 1).getFirst();
        }

        @Override public boolean specialSummonTogether(List<CardInstance> cards, int ctrl, List<BattlePosition> positions) {
            long free = java.util.stream.IntStream.range(0, 5).filter(state.player(ctrl)::monsterZoneUsable).count();
            for (int i = 0; i < cards.size(); i++)          // tout est vérifié AVANT de poser le premier
                if (!canBeSpecialSummoned(cards.get(i), positions.get(i)) || necroLocked(cards.get(i))) return false;
            if (free < cards.size()) return false;
            for (int i = 0; i < cards.size(); i++) specialSummon(cards.get(i), ctrl, positions.get(i));   // même lot d'événements
            return true;
        }

        @Override public boolean specialSummon(CardInstance c, int ctrl, BattlePosition pos) {
            // chez l'adversaire : les interdictions se lisent sur LUI (« 1 Kaiju par joueur » : le mien ne bloque pas le sien)
            if (!(ctrl == controller ? canBeSpecialSummoned(c, pos) : canBeSpecialSummonedBy(c, ctrl, pos)) || necroLocked(c)) return false;
            if (c.zone() == ZoneType.GRAVEYARD && hasOwnRule(c, EffectParts.RestrictionKind.SPECIAL_SUMMON_FROM_GRAVEYARD_TRIBUTES_DRAGON)) {
                List<CardInstance> dragons = dragonsToTribute(ctrl);              // Tyrant Dragon : 1 Dragon Sacrifié d'abord
                if (dragons.isEmpty()) return false;
                // au rejeu, l'état « déjà modifié » est le même : la décision de demander est stable
                boolean canAsk = dragons.size() > 1 && events.size() == eventsAtStart && !silentMutation;
                CardInstance fodder = canAsk ? select(ctrl, "ygocraft.select.tyrant_tribute", dragons, 1, 1).getFirst()
                        : dragons.contains(preparedTribute) ? preparedTribute : dragons.getFirst();
                tribute(fodder);
            }
            if (c.zone() == ZoneType.HAND && !payHandTax(c.controller(), c, true)) return false;            // Chain Energy
            int zone = state.player(ctrl).freeMonsterZone();
            if (zone < 0 || (!pos.isFaceUp() && noFaceDown())) return false;        // Light of Intervention
            moveCard(c, ZoneType.MONSTER_ZONE, zone, ctrl);
            effectSummoners.put(c.uid, new Object[]{c.incarnation(), source});
            c.setPosition(pos);
            c.setTurnPlaced(state.turnNumber());
            c.markSummonedThisTurn();
            events.add(new DuelEvent.Summoned(c.uid, ctrl, SummonType.SPECIAL));
            return true;
        }

        @Override public CardInstance battleDestroyerOf(CardInstance victim) {
            for (Map.Entry<Integer, List<Integer>> e : battleKills.entrySet())
                if (e.getValue().contains(victim.uid)) return state.card(e.getKey());
            return null;
        }

        @Override public List<CardInstance> destroyedByBattleThisTurn(CardInstance killer) {
            List<CardInstance> out = new ArrayList<>();
            for (int uid : battleKills.getOrDefault(killer.uid, List.of())) {
                CardInstance v = state.card(uid);
                if (v != null && v.zone() == ZoneType.GRAVEYARD) out.add(v);
            }
            return out;
        }

        @Override public void negateThisTurn(NegatedCategory category) {
            silentMutation = true;
            turnNegations.add(new Object[]{category, state.turnNumber()});
        }

        @Override public void skipNextPhase(int player, Phase phase) { silentMutation = true; skippedPhases.add(player + ":" + phase); }

        @Override public void borrowForTribute(CardInstance c) {
            silentMutation = true;
            lentMonster = new Object[]{c, c.incarnation(), controller, state.turnNumber()};
        }

        @Override public CardInstance borrowedTribute() { return DuelEngine.this.borrowedTribute(controller); }

        @Override public <T> T countingBorrowedTribute(java.util.function.Supplier<T> s) {
            PlayerState ps = state.player(controller);
            ps.setBorrowedMonster(borrowedTribute());
            try { return s.get(); } finally { ps.setBorrowedMonster(null); }
        }

        @Override public void allowSecondNormalSummon() {
            silentMutation = true;
            if (extraSummonGranted[controller] == state.turnNumber()) return;
            extraSummonGranted[controller] = state.turnNumber();
            if (state.player(controller).normalSummonUsed()) state.player(controller).setNormalSummonUsed(false);
            else extraSummonPending[controller] = state.turnNumber();
        }

        @Override public List<CardInstance> geminiSummonableNow() {
            return state.player(controller).monsters().stream().filter(m -> geminiSummonError(controller, m, true) == null).toList();
        }

        @Override public void summonGemini(CardInstance c) {
            if (geminiSummonError(controller, c, true) == null) placeGeminiSummon(controller, c, true);
        }

        @Override public void unlockGemini(CardInstance c) { if (c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()) c.unlockGemini(); }

        @Override public List<CardInstance> normalSummonableNow() {
            return state.player(controller).hand().stream().filter(c -> !legalTributes(controller, c, false).isEmpty()
                    || !legalTributes(controller, c, true).isEmpty()).toList();
        }

        private List<List<Integer>> withTributes(List<List<Integer>> legal) { return legal.stream().filter(l -> !l.isEmpty()).toList(); }

        @Override public List<CardInstance> tributeSummonableNow() {
            return state.player(controller).hand().stream().filter(c -> !withTributes(legalTributes(controller, c, false)).isEmpty()
                    || !withTributes(legalTributes(controller, c, true)).isEmpty()).toList();
        }

        @Override public java.util.Collection<CardInstance> leavingMaterials() { return leavingMaterials; }

        @Override public boolean tributeSummonNow() { return normalSummonNow(c -> true, true, true); }

        @Override public boolean tributeSummonNow(java.util.function.Predicate<CardInstance> which) { return normalSummonNow(which, true, true); }

        @Override public boolean normalSummonNow(java.util.function.Predicate<CardInstance> which, boolean maySet) {
            return normalSummonNow(which, maySet, false);
        }

        private boolean normalSummonNow(java.util.function.Predicate<CardInstance> which, boolean maySet, boolean tributeOnly) {
            List<CardInstance> can = (tributeOnly ? tributeSummonableNow() : normalSummonableNow()).stream().filter(which).toList();
            if (can.isEmpty()) return false;
            CardInstance c = select("ygocraft.select.normal_summon", can, 1, 1).getFirst();
            if (!can.contains(c)) {                   // le duel a changé depuis la question (règles) : on la repose
                answers.subList(--answerIndex, answers.size()).clear();
                c = select("ygocraft.select.normal_summon", can, 1, 1).getFirst();
            }
            List<List<Integer>> up = legalTributes(controller, c, false), down = legalTributes(controller, c, true);
            if (tributeOnly) { up = withTributes(up); down = withTributes(down); }
            if (!maySet) { if (up.isEmpty()) return false; down = List.of(); }
            boolean set = up.isEmpty() || !down.isEmpty() && chooseOption(controller, "ygocraft.select.summon_or_set",
                    List.of("ygocraft.ui.action.summon", "ygocraft.ui.action.set")) == 1;
            List<List<Integer>> legal = set ? down : up;
            if (legal.isEmpty()) return false;
            List<Integer> tributes = legal.getFirst();
            if (legal.size() > 1) {
                List<CardInstance> pool = legal.stream().flatMap(List::stream).distinct().map(state::card).toList();
                int min = legal.stream().mapToInt(List::size).min().getAsInt(), max = legal.stream().mapToInt(List::size).max().getAsInt();
                for (int attempt = 0; attempt < 8; attempt++) {             // redemandé tant que le choix n'est pas permis
                    Set<Integer> picked = new HashSet<>(select("ygocraft.select.tribute", pool, min, max).stream().map(t -> t.uid).toList());
                    var match = legal.stream().filter(l -> picked.equals(new HashSet<>(l))).findFirst();
                    if (match.isPresent()) { tributes = match.get(); break; }
                }
            }
            return placeNormalSummon(controller, c, tributes, set, -1, true) == null;
        }

        private boolean tributeFreePossible(CardInstance c, boolean set) {
            tributeFree = c;
            try { return normalSummonError(controller, c, List.of(), set, false) == null; } finally { tributeFree = null; }
        }

        @Override public List<CardInstance> normalSummonableWithoutTributes(int tributes) {
            return state.player(controller).hand().stream().filter(c -> c.data.isMonster() && SummonRules.tributesRequired(effectiveLevel(c)) == tributes
                    && !hasOwnRule(c, EffectParts.RestrictionKind.NORMAL_SUMMON_DISCARDS_HAND)
                    && (tributeFreePossible(c, false) || tributeFreePossible(c, true))).toList();
        }

        @Override public boolean normalSummonWithoutTributes(int tributes) {
            List<CardInstance> can = normalSummonableWithoutTributes(tributes);
            if (can.isEmpty()) return false;
            CardInstance c = select("ygocraft.select.normal_summon", can, 1, 1).getFirst();
            boolean up = tributeFreePossible(c, false), down = tributeFreePossible(c, true);
            boolean set = !up || down && chooseOption(controller, "ygocraft.select.summon_or_set",
                    List.of("ygocraft.ui.action.summon", "ygocraft.ui.action.set")) == 1;
            tributeFree = c;
            try { placeNormalSummon(controller, c, List.of(), set, -1, true); } finally { tributeFree = null; }
            state.player(controller).setNormalSummonUsed(true);
            return true;
        }

        @Override public boolean addable(CardInstance c) {
            return c.zone() != ZoneType.DECK || !ruleActive(EffectParts.RestrictionKind.NO_SEARCH) && !ruleActive(EffectParts.RestrictionKind.DECK_LOCKED)
                    && !deckAddsBlocked(c.owner);
        }

        @Override public int[] battleStats(int uid) { return battleStats.get(uid); }

        @Override public void gainEffectsThisTurn(CardInstance c, long cardId) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return;
            silentMutation = true;
            gainedEffects.computeIfAbsent(c.uid, k -> new ArrayList<>()).add(new long[]{c.incarnation(), state.turnNumber(), cardId});
        }

        @Override public void gainEffectsWhileOnField(CardInstance c, long cardId) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return;
            silentMutation = true;
            gainedEffects.computeIfAbsent(c.uid, k -> new ArrayList<>()).add(new long[]{c.incarnation(), -1, cardId});
        }

        @Override public void rename(CardInstance c, String name) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return;
            silentMutation = true;
            c.setNameOverride(name);
            permanentNames.put(c.uid, new Object[]{c.incarnation(), name});
        }

        @Override public void renameUntilTurn(CardInstance c, String name, int lastTurn) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return;
            silentMutation = true;
            c.setNameOverride(name);
            permanentNames.put(c.uid, new Object[]{c.incarnation(), name, lastTurn});
        }

        @Override public void forbidSpecialSummonsThisTurnExceptPendulum(int player) {
            silentMutation = true;
            floatingRestrictions.add(new Object[]{state.turnNumber(), EffectParts.RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_EXCEPT_PENDULUM,
                    (EffectParts.CardFilter) (c2, c) -> true, source, player});
        }

        @Override public void replaceWithEffectsOf(CardInstance c, CardInstance model, int lastTurn) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return;
            silentMutation = true;
            c.setNameOverride(model.data.name());
            permanentNames.put(c.uid, new Object[]{c.incarnation(), model.data.name(), lastTurn});
            gainedEffects.computeIfAbsent(c.uid, k -> new ArrayList<>()).add(new long[]{c.incarnation(), lastTurn, model.data.id(), 2});
        }

        @Override public void banishUntilStandbyAfter(CardInstance c, int turns) {
            int before = fieldReturns.size();
            banishUntilNextStandbyFreeingZone(c, controller);
            if (fieldReturns.size() == before) return;
            fieldReturns.get(before)[2] = -1;                               // Standby Phase de l'un ou l'autre joueur
            fieldReturns.get(before)[6] = state.turnNumber() + turns - 1;
        }

        @Override public void borrowActivatedEffects(CardInstance c, long cardId) {
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return;
            silentMutation = true;
            gainedEffects.computeIfAbsent(c.uid, k -> new ArrayList<>()).add(new long[]{c.incarnation(), state.turnNumber(), cardId, 1});
        }

        @Override public boolean removedByOpponentEffect(CardInstance c) {
            int[] by = removedBy.get(c.uid);
            return by != null && by[0] == c.incarnation() && by[1] != controller;
        }

        @Override public boolean leftFieldByEffect(CardInstance c) {
            Integer i = leftByEffect.get(c.uid);
            return i != null && i == c.incarnation();
        }

        @Override public void negateSummonAndBanish(CardInstance monster) {
            if (monster.zone() != ZoneType.MONSTER_ZONE) return;
            if (summonNegationProof(monster)) return;
            annulled.put(monster.uid, monster.incarnation());
            events.add(new DuelEvent.SummonNegated(monster.uid));
            banish(monster);
            monster.clearProperlySummoned();
        }

        @Override public void muteUntilDamageStepEnds(int player) { silentMutation = true; damageStepMuted = player; }

        @Override public void negateEffectsUntilDamageStepEnds(CardInstance c) {
            if (!c.zone().isOnField() || !c.isFaceUp() || shielded(c)) return;
            silentMutation = true;
            damageStepNegated.put(c.uid, c.incarnation());
        }

        @Override public void negateEffects(CardInstance c) {
            if (!c.zone().isOnField() || ownShielded(c, source)) return;
            silentMutation = true;
            negatedVictims.put(c.uid, c.incarnation());
        }

        @Override public void copyUntilEndPhase(CardInstance c, CardInstance of) {
            if (c.zone() != ZoneType.MONSTER_ZONE && c.zone() != ZoneType.FIELD_ZONE || !c.isFaceUp() || of.isDisguised()) return;
            silentMutation = true;
            c.copy(of);
        }

        @Override public void copyUntil(CardInstance c, CardInstance of, int lastTurn) {
            copyUntilEndPhase(c, of);
            if (c.isCopying()) c.keepCopyUntil(lastTurn);
        }

        @Override public void halveLifePoints(int player) { changeLp(player, -(state.player(player).lifePoints() / 2)); }

        @Override public void noBattlePhaseThisTurn() { silentMutation = true; noBattlePhaseTurn = state.turnNumber(); }

        @Override public void skipNextTurn(int player) { silentMutation = true; skippedTurns.add(player); }

        @Override public void addAttacksThisTurn(CardInstance c, int n) {
            int[] old = addedAttacks.get(c.uid);
            int had = old != null && old[0] == c.incarnation() && old[1] == state.turnNumber() ? old[2] : 0;
            addedAttacks.put(c.uid, new int[]{c.incarnation(), state.turnNumber(), had + n});
        }

        @Override public void addToExtraDeckFaceUp(CardInstance c) {
            DuelEngine.this.moveCard(c, ZoneType.EXTRA_DECK, -1);
            c.setFaceUp(true);
        }

        @Override public boolean setFromHand(CardInstance c) { return setFromHandOnto(c, c.controller()); }

        @Override public boolean setFromHandOnto(CardInstance c, int player) {
            if (c.zone() != ZoneType.HAND && c.zone() != ZoneType.DECK && c.zone() != ZoneType.BANISHED && c.zone() != ZoneType.GRAVEYARD
                    || c.zone() == ZoneType.GRAVEYARD && necroLocked(c) || c.data.isMonster() && !hasOwnRule(c, EffectParts.RestrictionKind.MAY_BE_SET_AS_SPELL) || spellTrapsLocked() || cannotSetSpellTraps(controller) || prohibited(c)
                    || hasOwnRule(c, EffectParts.RestrictionKind.PLACED_ONLY_BY_EFFECT)) return false;
            PlayerState ps = state.player(player);
            if (c.data.isSpell() && c.data.spellType() == SpellType.FIELD) {
                if (ps.fieldZone() != null) moveCard(ps.fieldZone(), ZoneType.GRAVEYARD, -1);
                moveCard(c, ZoneType.FIELD_ZONE, 0, player);
            } else {
                if (ps.freeSpellTrapZone() < 0) return false;
                moveCard(c, ZoneType.SPELL_TRAP_ZONE, ps.freeSpellTrapZone(), player);
            }
            c.setFaceUp(false);
            c.setTurnPlaced(state.turnNumber());                // pas activable ce tour-ci (règle des cartes Posées)
            events.add(new DuelEvent.SpellTrapSet(c.uid, player));
            return true;
        }

        @Override public boolean isToon(CardInstance c) { return DuelEngine.this.isToon(c); }

        @Override public void flipWithoutEffect(CardInstance c, BattlePosition pos) {
            if (c.zone() != ZoneType.MONSTER_ZONE || c.position() == pos || (!pos.isFaceUp() && (c.isToken() || c.isTrapMonster() || noFaceDown()))) return;
            BattlePosition old = c.position();
            c.setPosition(pos);
            events.add(new DuelEvent.PositionChanged(c.uid, pos, old));   // pas de queueFlipTriggers : l'effet FLIP ne s'active pas
        }

        @Override public boolean canBeTurnedFaceDown(CardInstance c) {
            return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && !shielded(c) && !c.isToken() && !c.isTrapMonster() && !noFaceDown()
                    && !(c.data.isMonster() && c.data.monster().isLink());
        }

        @Override public void changePosition(CardInstance c, BattlePosition pos) {
            if (c.zone() != ZoneType.MONSTER_ZONE || c.position() == pos || shielded(c) || (!pos.isFaceUp() && (c.isToken() || c.isTrapMonster() || noFaceDown()))) return;
            if (c.data.isMonster() && c.data.monster().isLink() && !pos.isAttack()) return;   // pas de position défense
            BattlePosition old = c.position();
            boolean flipped = !old.isFaceUp() && pos.isFaceUp();
            if (old.isFaceUp() && !pos.isFaceUp()) turnFaceDown(c);   // Ready for Intercepting : effets qui s'appliquaient perdus
            c.setPosition(pos);
            events.add(new DuelEvent.PositionChanged(c.uid, pos, old));
            if (!pos.isFaceUp()) hiders.put(c.uid, new int[]{c.incarnation(), controller});
            if (flipped) queueFlipTriggers(c);          // retourné face recto par un effet : son effet FLIP se déclenche
        }

        @Override public void modifyStats(CardInstance c, int atk, int def) {
            if (shielded(c)) return;
            silentMutation = true;
            c.addStatModifier(atk, def);
        }

        @Override public void equip(CardInstance equipCard, CardInstance monster, int atkBonus, int defBonus) {
            // détruite en chaîne avant sa résolution : elle n'équipe plus (sinon bonus fantôme, plantage quand elle retourne au Deck)
            if (equipCard.zone() == ZoneType.GRAVEYARD || equipCard.zone() == ZoneType.BANISHED) return;
            silentMutation = true;
            equipCard.setEquippedTo(monster.uid);
            monster.addStatModifier(atkBonus, defBonus);
            equipBonus.put(equipCard.uid, new int[]{monster.uid, atkBonus, defBonus});
            events.add(new DuelEvent.Equipped(equipCard.uid, monster.uid));
        }
    }

    /** Accès en lecture aux données (utile pour l'UI/IA). */
    public CardData cardData(long id) { return cards.get(id); }
}
