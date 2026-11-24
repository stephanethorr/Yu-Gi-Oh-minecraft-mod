package com.ygocraft.engine;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardRepository;
import com.ygocraft.engine.card.SpellSpeed;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.event.DuelEvent;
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

import java.util.ArrayDeque;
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
    private List<DuelEvent> recentEvents = List.of();
    private String responseWindow;            // null = pas de fenêtre ouverte
    private int[] pendingAttack;              // {attackerUid, targetUid}
    private final Deque<PendingTrigger> pendingTriggers = new ArrayDeque<>();
    private final Map<Integer, int[]> equipBonus = new HashMap<>();   // equipUid → {monsterUid, atk, def}
    private final Set<String> softOptUsed = new HashSet<>();
    private final Set<String> hardOptUsed = new HashSet<>();

    public DuelEngine(CardRepository cards, CardScriptRegistry scripts, DuelConfig config, long seed) {
        this.cards = cards;
        this.scripts = scripts;
        this.config = config;
        this.state = new DuelState(config.startingLp());
        this.rng = new SplittableRandom(seed);
    }

    public DuelState state() { return state; }

    // =====================================================================================
    // Démarrage
    // =====================================================================================

    public List<DuelEvent> start(DuelDeck deck0, DuelDeck deck1, int firstPlayer) {
        events.clear();
        DuelDeck[] decks = {deck0, deck1};
        for (int p = 0; p < 2; p++) {
            for (long id : decks[p].main()) state.createCard(cards.get(id), p, ZoneType.DECK);
            for (long id : decks[p].extra()) state.createCard(cards.get(id), p, ZoneType.EXTRA_DECK);
            state.shuffleDeck(p, rng);
            for (int i = 0; i < config.startingHand(); i++) draw(p);
        }
        startTurn(firstPlayer);
        return flush();
    }

    // =====================================================================================
    // Décision en attente
    // =====================================================================================

    public PendingDecision pendingDecision() {
        if (state.isOver()) return new PendingDecision.DuelOver(-1, state.winner(), state.endReason());
        if (!pendingTriggers.isEmpty()) {
            PendingTrigger t = pendingTriggers.peek();
            CardInstance c = state.card(t.uid());
            EffectDefinition e = effect(c, t.key());
            return new PendingDecision.PlaceTrigger(t.player(), describe(c, e), e.optional());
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
            if (c.controller() != player) continue;
            if (c.zone() != ZoneType.HAND && !c.zone().isOnField()) continue;
            for (EffectDefinition e : scripts.effectsOf(c.data.id())) {
                if (canActivate(player, c, e)) out.add(describe(c, e));
            }
        }
        return out;
    }

    // =====================================================================================
    // Soumission d'actions
    // =====================================================================================

    public SubmitResult submit(int player, Action action) {
        if (state.isOver()) return SubmitResult.rejected(E_DUEL_OVER, pendingDecision());
        events.clear();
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
        };
        if (error != null) {
            events.clear();
            return SubmitResult.rejected(error, pendingDecision());
        }
        checkStateBased();
        if (state.isOver()) events.add(new DuelEvent.DuelEnded(state.winner(), state.endReason()));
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
        if (c == null || c.zone() != ZoneType.HAND || c.owner != player || !SummonRules.canBeNormalSummoned(c.data))
            return E_INVALID_CARD;
        PlayerState ps = state.player(player);
        if (ps.normalSummonUsed()) return E_ALREADY_SUMMONED;
        int required = SummonRules.tributesRequired(c.data.monster().level());
        if (tributeUids.size() != required || new HashSet<>(tributeUids).size() != required) return E_TRIBUTES;
        for (int t : tributeUids) {
            CardInstance tc = state.card(t);
            if (tc == null || tc.zone() != ZoneType.MONSTER_ZONE || tc.controller() != player) return E_TRIBUTES;
        }
        if (required == 0 && ps.freeMonsterZone() < 0) return E_NO_ZONE;

        for (int t : tributeUids) moveCard(state.card(t), ZoneType.GRAVEYARD, -1);
        // zone choisie par le joueur (glisser-déposer) si elle est libre après les sacrifices, sinon la première libre
        int zone = wantedZone >= 0 && wantedZone < PlayerState.MONSTER_ZONES && ps.monsterZone(wantedZone) == null ? wantedZone : ps.freeMonsterZone();
        moveCard(c, ZoneType.MONSTER_ZONE, zone, player);
        c.setPosition(set ? BattlePosition.FACE_DOWN_DEFENSE : BattlePosition.FACE_UP_ATTACK);
        c.setTurnPlaced(state.turnNumber());
        c.markSummonedThisTurn();
        ps.setNormalSummonUsed(true);
        if (set) {
            events.add(new DuelEvent.MonsterSet(c.uid, player));
        } else {
            SummonType type = required > 0 ? SummonType.TRIBUTE : SummonType.NORMAL;
            events.add(new DuelEvent.Summoned(c.uid, player, type));
            openResponseWindow("summon:" + c.uid);
        }
        return null;
    }

    private String flipSummon(int player, int uid) {
        String err = requireOpenMainPhase(player);
        if (err != null) return err;
        CardInstance c = state.card(uid);
        if (c == null || c.zone() != ZoneType.MONSTER_ZONE || c.controller() != player
                || c.position() != BattlePosition.FACE_DOWN_DEFENSE
                || c.turnPlaced() == state.turnNumber() || c.positionChangedThisTurn())
            return E_INVALID_CARD;
        c.setPosition(BattlePosition.FACE_UP_ATTACK);
        c.markPositionChanged();
        events.add(new DuelEvent.PositionChanged(uid, BattlePosition.FACE_UP_ATTACK));
        events.add(new DuelEvent.Summoned(uid, player, SummonType.FLIP));
        queueFlipTriggers(c);
        if (pendingTriggers.isEmpty()) openResponseWindow("summon:" + uid);
        return null;
    }

    private String changePosition(int player, int uid) {
        String err = requireOpenMainPhase(player);
        if (err != null) return err;
        CardInstance c = state.card(uid);
        if (c == null || c.zone() != ZoneType.MONSTER_ZONE || c.controller() != player || !c.position().isFaceUp()
                || c.turnPlaced() == state.turnNumber() || c.positionChangedThisTurn())
            return E_INVALID_CARD;
        BattlePosition np = c.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
        c.setPosition(np);
        c.markPositionChanged();
        events.add(new DuelEvent.PositionChanged(uid, np));
        return null;
    }

    private String setSpellTrap(int player, int handUid, int wantedZone) {
        String err = requireOpenMainPhase(player);
        if (err != null) return err;
        CardInstance c = state.card(handUid);
        if (c == null || c.zone() != ZoneType.HAND || c.owner != player || c.data.isMonster()) return E_INVALID_CARD;
        PlayerState ps = state.player(player);
        if (c.data.isSpell() && c.data.spellType() == SpellType.FIELD) {
            if (ps.fieldZone() != null) moveCard(ps.fieldZone(), ZoneType.GRAVEYARD, -1);
            moveCard(c, ZoneType.FIELD_ZONE, 0, player);
        } else {
            int zone = wantedZone >= 0 && wantedZone < PlayerState.SPELL_TRAP_ZONES && ps.spellTrapZone(wantedZone) == null
                    ? wantedZone : ps.freeSpellTrapZone();
            if (zone < 0) return E_NO_ZONE;
            moveCard(c, ZoneType.SPELL_TRAP_ZONE, zone, player);
        }
        c.setFaceUp(false);
        c.setTurnPlaced(state.turnNumber());
        events.add(new DuelEvent.SpellTrapSet(c.uid, player));
        return null;
    }

    // ---------------------------------------------------------------- activation & chaîne

    private boolean canActivate(int player, CardInstance c, EffectDefinition e) {
        if (!e.type().isActivated() || e.type().isTriggerLike()) return false; // déclencheurs : via pendingTriggers
        if (c.controller() != player) return false;
        if (e.oncePerTurn() && softOptUsed.contains(c.uid + ":" + e.key())) return false;
        if (e.hardOncePerTurn() && hardOptUsed.contains(player + ":" + c.data.id() + ":" + e.key())) return false;

        boolean openState = state.chain().isEmpty() && responseWindow == null && pendingTriggers.isEmpty();
        boolean hasPriority = openState ? player == state.turnPlayer() : player == state.priorityPlayer();
        if (!hasPriority) return false;

        SpellSpeed speed = e.speedFor(c.data);
        if (!state.chain().accepts(speed)) return false;
        if (speed == SpellSpeed.ONE && !(openState && state.phase().isMain())) return false;
        if (state.battleStep() == BattleStep.DAMAGE && !e.allowedInDamageStep()) return false;

        switch (e.type()) {
            case CARD_ACTIVATION -> {
                if (c.zone().isOnField() && c.isFaceUp()) return false;          // déjà activée
                if (c.data.isTrap()) {
                    if (c.zone() != ZoneType.SPELL_TRAP_ZONE || c.turnPlaced() >= state.turnNumber()) return false;
                } else if (c.data.isSpell()) {
                    if (c.zone() == ZoneType.HAND) {
                        if (player != state.turnPlayer()) return false;
                        if (c.data.spellType() != SpellType.FIELD && state.player(player).freeSpellTrapZone() < 0)
                            return false;
                    } else if (c.data.spellType() == SpellType.QUICK_PLAY && c.turnPlaced() >= state.turnNumber()) {
                        return false;
                    }
                } else return false;
            }
            case IGNITION, QUICK -> {
                if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp()) return false;
            }
            default -> { return false; }
        }
        Ctx ctx = new Ctx(c, player, List.of());
        return e.condition().test(ctx) && e.cost().canPay(ctx) && e.targeting().isSatisfiable(ctx);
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
        List<CardInstance> candidates = e.targeting().candidates(ctx);
        if (a.targetUids().size() < e.targeting().min() || a.targetUids().size() > e.targeting().max()
                || new HashSet<>(a.targetUids()).size() != a.targetUids().size())
            return E_BAD_TARGETS;
        for (int t : a.targetUids()) if (candidates.stream().noneMatch(x -> x.uid == t)) return E_BAD_TARGETS;

        if (isTrigger) pendingTriggers.poll();

        // 1) la carte va sur le terrain / se retourne (activation d'une Magie/Piège)
        if (e.type() == EffectType.CARD_ACTIVATION) {
            PlayerState ps = state.player(player);
            if (c.zone() == ZoneType.HAND) {
                if (c.data.spellType() == SpellType.FIELD) {
                    if (ps.fieldZone() != null) moveCard(ps.fieldZone(), ZoneType.GRAVEYARD, -1);
                    moveCard(c, ZoneType.FIELD_ZONE, 0, player);
                } else {
                    moveCard(c, ZoneType.SPELL_TRAP_ZONE, ps.freeSpellTrapZone(), player);
                }
            }
            c.setFaceUp(true);
        }
        // 2) OPT, 3) coût (avant « ; »), 4) maillon
        if (e.oncePerTurn()) softOptUsed.add(c.uid + ":" + e.key());
        if (e.hardOncePerTurn()) hardOptUsed.add(player + ":" + c.data.id() + ":" + e.key());
        List<CardInstance> targets = a.targetUids().stream().map(state::card).toList();
        e.cost().pay(new Ctx(c, player, targets));
        ChainLink link = new ChainLink(state.chain().nextNumber(), c, e, player, e.speedFor(c.data), a.targetUids());
        state.chain().push(link);
        events.add(new DuelEvent.ChainLinkAdded(link.number(), c.uid, e.key(), player));

        if (pendingTriggers.isEmpty()) {
            state.setPriority(DuelState.opponentOf(player));
            state.setConsecutivePasses(0);
            if (responseWindow == null) responseWindow = "chain";
        }
        return null;
    }

    private String pass(int player) {
        if (!pendingTriggers.isEmpty()) {
            PendingTrigger t = pendingTriggers.peek();
            if (t.player() != player) return E_NO_PRIORITY;
            if (!effect(state.card(t.uid()), t.key()).optional()) return E_CANNOT_ACTIVATE;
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
            closeResponseWindow();                                   // personne n'a répondu
        } else if (state.consecutivePasses() >= 2) {
            resolveChain();
        } else {
            state.setPriority(DuelState.opponentOf(player));
        }
        return null;
    }

    private void afterTriggersPlaced(int lastPlayer) {
        if (!pendingTriggers.isEmpty()) return;
        if (state.chain().isEmpty()) {
            if (responseWindow == null) closeResponseWindow();
        } else {
            state.setPriority(DuelState.opponentOf(state.chain().top().controller()));
            state.setConsecutivePasses(0);
            if (responseWindow == null) responseWindow = "chain";
        }
    }

    private void resolveChain() {
        while (!state.chain().isEmpty()) {
            ChainLink link = state.chain().pop();
            CardInstance src = link.source();
            EffectDefinition e = link.effect();
            boolean isCardActivation = e.type() == EffectType.CARD_ACTIVATION;
            // une Magie/Piège détruite en chaîne avant sa résolution ne se résout pas
            boolean fizzled = isCardActivation && !(src.zone().isOnField() && src.isFaceUp());
            if (!fizzled) {
                List<CardInstance> targets = link.targetUids().stream().map(state::card).toList();
                e.resolution().resolve(new Ctx(src, link.controller(), targets));
            }
            events.add(new DuelEvent.ChainLinkResolved(link.number(), src.uid, fizzled));
            if (isCardActivation && src.zone().isOnField() && !staysOnField(src)) {
                moveCard(src, ZoneType.GRAVEYARD, -1);
            }
        }
        events.add(new DuelEvent.ChainResolved());
        recentEvents = List.copyOf(events);
        checkStateBased();
        closeResponseWindow();
    }

    private boolean staysOnField(CardInstance c) {
        if (c.data.isSpell()) {
            if (c.data.spellType() == SpellType.EQUIP) return equipBonus.containsKey(c.uid);
            return c.data.spellType().staysOnField();
        }
        return c.data.isTrap() && c.data.trapType().staysOnField();
    }

    private void openResponseWindow(String trigger) {
        recentEvents = List.copyOf(events);
        responseWindow = trigger;
        state.setPriority(DuelState.opponentOf(state.turnPlayer()));
        state.setConsecutivePasses(0);
    }

    private void closeResponseWindow() {
        responseWindow = null;
        state.setPriority(state.turnPlayer());
        state.setConsecutivePasses(0);
        if (pendingAttack != null && !state.isOver()) performDamageStep();
    }

    // ---------------------------------------------------------------- combat

    private String declareAttack(int player, int attackerUid, int targetUid) {
        if (player != state.turnPlayer()) return E_NOT_YOUR_TURN;
        if (state.phase() != Phase.BATTLE || state.battleStep() != BattleStep.BATTLE) return E_WRONG_PHASE;
        if (!state.chain().isEmpty() || responseWindow != null || pendingAttack != null) return E_CHAIN_OPEN;
        CardInstance atk = state.card(attackerUid);
        if (atk == null || atk.zone() != ZoneType.MONSTER_ZONE || atk.controller() != player
                || atk.position() != BattlePosition.FACE_UP_ATTACK || atk.attacksThisTurn() > 0)
            return E_CANNOT_ATTACK;
        List<CardInstance> oppMonsters = state.player(DuelState.opponentOf(player)).monsters();
        if (targetUid == Action.DeclareAttack.DIRECT) {
            if (!oppMonsters.isEmpty()) return E_CANNOT_ATTACK;
        } else if (oppMonsters.stream().noneMatch(m -> m.uid == targetUid)) {
            return E_CANNOT_ATTACK;
        }
        atk.markAttacked();
        events.add(new DuelEvent.AttackDeclared(attackerUid, targetUid));
        pendingAttack = new int[]{attackerUid, targetUid};
        openResponseWindow("attack:" + attackerUid);
        return null;
    }

    /**
     * Damage Step complète. TODO(étape 2) : fenêtres de réponse à chaque sous-étape, rejeu
     * (replay) si la cible disparaît, effets « during damage calculation ».
     */
    private void performDamageStep() {
        int attackerUid = pendingAttack[0], targetUid = pendingAttack[1];
        pendingAttack = null;
        CardInstance atk = state.card(attackerUid);
        if (atk.zone() != ZoneType.MONSTER_ZONE || atk.controller() != state.turnPlayer()) return;
        CardInstance def = targetUid == Action.DeclareAttack.DIRECT ? null : state.card(targetUid);
        if (def != null && def.zone() != ZoneType.MONSTER_ZONE) return;  // TODO replay

        state.setBattleStep(BattleStep.DAMAGE);
        setTiming(DamageStepTiming.START);
        setTiming(DamageStepTiming.BEFORE_CALCULATION);
        boolean flipped = false;
        if (def != null && def.position() == BattlePosition.FACE_DOWN_DEFENSE) {
            def.setPosition(BattlePosition.FACE_UP_DEFENSE);
            events.add(new DuelEvent.PositionChanged(def.uid, BattlePosition.FACE_UP_DEFENSE));
            flipped = true;
        }
        setTiming(DamageStepTiming.CALCULATION);
        List<CardInstance> destroyed = new ArrayList<>();
        int attacker = atk.controller(), defender = DuelState.opponentOf(attacker);
        int a = effectiveAtk(atk);
        if (def == null) {
            battleDamage(defender, a);
        } else if (def.position().isAttack()) {
            int d = effectiveAtk(def);
            if (a > d) { destroyed.add(def); battleDamage(defender, a - d); }
            else if (a < d) { destroyed.add(atk); battleDamage(attacker, d - a); }
            else if (a > 0) { destroyed.add(atk); destroyed.add(def); }
        } else {
            int d = effectiveDef(def);
            if (a > d) destroyed.add(def);
            else if (a < d) battleDamage(attacker, d - a);
        }
        setTiming(DamageStepTiming.AFTER_CALCULATION);
        if (flipped) queueFlipTriggers(def);
        setTiming(DamageStepTiming.END);
        for (CardInstance c : destroyed) {
            events.add(new DuelEvent.CardDestroyed(c.uid, true));
            moveCard(c, ZoneType.GRAVEYARD, -1);
        }
        state.setDamageTiming(null);
        state.setBattleStep(BattleStep.BATTLE);
        events.add(new DuelEvent.PhaseChanged(Phase.BATTLE, BattleStep.BATTLE, null));
        checkStateBased();
    }

    private void setTiming(DamageStepTiming t) {
        state.setDamageTiming(t);
        events.add(new DuelEvent.PhaseChanged(Phase.BATTLE, BattleStep.DAMAGE, t));
    }

    private void battleDamage(int player, int amount) {
        if (amount <= 0) return;
        events.add(new DuelEvent.BattleDamage(player, amount));
        changeLp(player, -amount);
    }

    private void queueFlipTriggers(CardInstance c) {
        for (EffectDefinition e : scripts.effectsOf(c.data.id())) {
            if (e.type() != EffectType.FLIP) continue;
            Ctx ctx = new Ctx(c, c.controller(), List.of());
            if (e.targeting().isSatisfiable(ctx) && e.condition().test(ctx))
                pendingTriggers.add(new PendingTrigger(c.uid, e.key(), c.controller()));
        }
    }

    // ---------------------------------------------------------------- phases & tours

    private String nextPhase(int player) {
        if (player != state.turnPlayer()) return E_NOT_YOUR_TURN;
        if (!state.chain().isEmpty() || responseWindow != null || pendingAttack != null || !pendingTriggers.isEmpty())
            return E_CHAIN_OPEN;
        switch (state.phase()) {
            case MAIN1 -> {
                if (state.turnNumber() == 1) endTurn();
                else {
                    setPhase(Phase.BATTLE, BattleStep.START);
                    setPhase(Phase.BATTLE, BattleStep.BATTLE);
                }
            }
            case BATTLE -> {
                setPhase(Phase.BATTLE, BattleStep.END);
                setPhase(Phase.MAIN2, null);
            }
            case MAIN2 -> endTurn();
            default -> { return E_WRONG_PHASE; }
        }
        return null;
    }

    private void setPhase(Phase p, BattleStep step) {
        state.setPhase(p);
        state.setBattleStep(step);
        events.add(new DuelEvent.PhaseChanged(p, step, null));
    }

    private void startTurn(int player) {
        state.startNewTurn(player);
        softOptUsed.clear();
        hardOptUsed.clear();
        events.add(new DuelEvent.TurnStarted(state.turnNumber(), player));
        setPhase(Phase.DRAW, null);
        boolean skipDraw = state.turnNumber() == 1 && !config.firstPlayerDraws();
        if (!skipDraw && !draw(player)) return;
        // TODO(étape 2) : fenêtres de réponse en Draw/Standby Phase, effets « during your Standby Phase ».
        setPhase(Phase.STANDBY, null);
        setPhase(Phase.MAIN1, null);
    }

    private void endTurn() {
        setPhase(Phase.END, null);
        // TODO(étape 2) : effets de End Phase, limite de main (6) avec choix de défausse.
        startTurn(DuelState.opponentOf(state.turnPlayer()));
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
        return true;
    }

    private void moveCard(CardInstance c, ZoneType to, int sequence) { moveCard(c, to, sequence, c.controller()); }

    private void moveCard(CardInstance c, ZoneType to, int sequence, int controller) {
        ZoneType from = c.zone();
        if (from.isOnField() && !to.isOnField()) onLeaveField(c);
        state.moveCard(c, to, controller, sequence);
        events.add(new DuelEvent.CardMoved(c.uid, from, to));
    }

    private void onLeaveField(CardInstance c) {
        int[] eq = equipBonus.remove(c.uid);
        if (eq != null) {
            CardInstance m = state.card(eq[0]);
            if (m.zone() == ZoneType.MONSTER_ZONE) m.addStatModifier(-eq[1], -eq[2]);
        }
    }

    private void changeLp(int player, int delta) {
        int old = state.player(player).lifePoints();
        state.setLifePoints(player, old + delta);
        events.add(new DuelEvent.LifePointsChanged(player, old, state.player(player).lifePoints()));
    }

    /** Vérifications d'état permanentes (LP à 0, Équipements orphelins…). */
    private void checkStateBased() {
        for (Map.Entry<Integer, int[]> en : List.copyOf(equipBonus.entrySet())) {
            CardInstance m = state.card(en.getValue()[0]);
            if (m.zone() != ZoneType.MONSTER_ZONE || !m.isFaceUp()) moveCard(state.card(en.getKey()), ZoneType.GRAVEYARD, -1);
        }
        boolean l0 = state.player(0).lifePoints() <= 0, l1 = state.player(1).lifePoints() <= 0;
        if (l0 && l1) state.endDuel(2, "both_lp_zero");
        else if (l0) state.endDuel(1, "lp_zero");
        else if (l1) state.endDuel(0, "lp_zero");
    }

    private List<DuelEvent> flush() {
        List<DuelEvent> out = List.copyOf(events);
        events.clear();
        return out;
    }

    private EffectDefinition effect(CardInstance c, String key) {
        var s = scripts.get(c.data.id());
        return s == null ? null : s.effect(key);
    }

    private ActivatableEffect describe(CardInstance c, EffectDefinition e) {
        Ctx ctx = new Ctx(c, c.controller(), List.of());
        List<Integer> cands = e.targeting().required()
                ? e.targeting().candidates(ctx).stream().map(x -> x.uid).toList() : List.of();
        return new ActivatableEffect(c.uid, e.key(), e.targeting().min(), e.targeting().max(), cands);
    }

    // ---------------------------------------------------------------- stats continues

    public int effectiveAtk(CardInstance c) { return Math.max(0, c.currentAtk() + auraBonus(c, true)); }
    public int effectiveDef(CardInstance c) { return Math.max(0, c.currentDef() + auraBonus(c, false)); }

    private int auraBonus(CardInstance target, boolean atk) {
        int sum = 0;
        for (CardInstance src : state.allCards()) {
            if (!src.zone().isOnField() || !src.isFaceUp()) continue;
            for (EffectDefinition e : scripts.effectsOf(src.data.id())) {
                if (e.aura() == null) continue;
                if (e.aura().affected().test(new Ctx(src, src.controller(), List.of()), target))
                    sum += atk ? e.aura().atk() : e.aura().def();
            }
        }
        return sum;
    }

    /** Vue filtrée avec les stats effectives (auras incluses). */
    public DuelView viewFor(int viewer) {
        DuelView raw = state.viewFor(viewer);
        List<CardView> cards = raw.cards().stream().map(v -> {
            if (v.hidden() || v.zone() != ZoneType.MONSTER_ZONE) return v;
            CardInstance c = state.card(v.uid());
            return new CardView(v.uid(), v.cardId(), v.controller(), v.zone(), v.sequence(), v.position(),
                    v.faceUp(), effectiveAtk(c), effectiveDef(c));
        }).toList();
        return new DuelView(raw.viewer(), raw.turnNumber(), raw.turnPlayer(), raw.phase(), raw.lifePoints(),
                raw.handSizes(), raw.deckSizes(), raw.extraSizes(), cards, raw.chain());
    }

    // =====================================================================================
    // Contexte d'effet (seule API exposée aux scripts)
    // =====================================================================================

    private final class Ctx implements EffectContext {
        private final CardInstance source;
        private final int controller;
        private final List<CardInstance> targets;
        private final Map<Integer, ZoneType> targetZones = new HashMap<>();

        Ctx(CardInstance source, int controller, List<CardInstance> targets) {
            this.source = source;
            this.controller = controller;
            this.targets = targets;
            for (CardInstance t : targets) targetZones.put(t.uid, t.zone());
        }

        @Override public DuelState state() { return state; }
        @Override public CardInstance source() { return source; }
        @Override public int controller() { return controller; }
        @Override public List<CardInstance> targets() { return targets; }
        @Override public List<DuelEvent> recentEvents() { return recentEvents; }
        @Override public int effectiveAtk(CardInstance c) { return DuelEngine.this.effectiveAtk(c); }
        @Override public int effectiveDef(CardInstance c) { return DuelEngine.this.effectiveDef(c); }

        @Override public boolean isStillValidTarget(CardInstance t) {
            // simplification : même zone qu'à l'activation (TODO : identité « nouvelle carte » complète)
            return targetZones.get(t.uid) == t.zone();
        }

        @Override public boolean destroy(CardInstance c) {
            if (!c.zone().isOnField()) return false;
            events.add(new DuelEvent.CardDestroyed(c.uid, false));
            moveCard(c, ZoneType.GRAVEYARD, -1);
            return true;
        }

        @Override public void sendToGraveyard(CardInstance c) { moveCard(c, ZoneType.GRAVEYARD, -1); }
        @Override public void banish(CardInstance c) { moveCard(c, ZoneType.BANISHED, -1); }
        @Override public void returnToHand(CardInstance c) { moveCard(c, ZoneType.HAND, -1); }

        @Override public void draw(int player, int count) {
            for (int i = 0; i < count; i++) if (!DuelEngine.this.draw(player)) return;
        }

        @Override public void inflictDamage(int player, int amount) { changeLp(player, -amount); }
        @Override public void gainLifePoints(int player, int amount) { changeLp(player, amount); }

        @Override public boolean specialSummon(CardInstance c, int ctrl, BattlePosition pos) {
            int zone = state.player(ctrl).freeMonsterZone();
            if (zone < 0) return false;
            moveCard(c, ZoneType.MONSTER_ZONE, zone, ctrl);
            c.setPosition(pos);
            c.setTurnPlaced(state.turnNumber());
            c.markSummonedThisTurn();
            events.add(new DuelEvent.Summoned(c.uid, ctrl, SummonType.SPECIAL));
            return true;
        }

        @Override public void changePosition(CardInstance c, BattlePosition pos) {
            if (c.zone() != ZoneType.MONSTER_ZONE || c.position() == pos) return;
            c.setPosition(pos);
            events.add(new DuelEvent.PositionChanged(c.uid, pos));
        }

        @Override public void modifyStats(CardInstance c, int atk, int def) { c.addStatModifier(atk, def); }

        @Override public void equip(CardInstance equipCard, CardInstance monster, int atkBonus, int defBonus) {
            equipCard.setEquippedTo(monster.uid);
            monster.addStatModifier(atkBonus, defBonus);
            equipBonus.put(equipCard.uid, new int[]{monster.uid, atkBonus, defBonus});
        }
    }

    /** Accès en lecture aux données (utile pour l'UI/IA). */
    public CardData cardData(long id) { return cards.get(id); }
}
