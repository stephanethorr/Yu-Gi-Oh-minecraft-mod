package com.ygocraft.core.duel;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.Message.ActionRejected;
import com.ygocraft.core.protocol.Message.DuelActionMsg;
import com.ygocraft.core.protocol.Message.DuelClosed;
import com.ygocraft.core.protocol.Message.DuelOpened;
import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.protocol.Message.DuelSnapshot;
import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.SubmitResult;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.DuelView;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Un duel en cours côté serveur : relie le moteur aux joueurs et aux spectateurs.
 *
 * <p>Ne fait AUCUN envoi réseau : chaque méthode renvoie la liste des messages à envoyer
 * ({@link Outbound}). Le mod les sérialise avec {@code ProtocolCodec} et les envoie. Tout est
 * donc testable sans Minecraft.</p>
 *
 * <p>Thread : appelé uniquement depuis le thread serveur (actions reçues, puis {@link #tick} chaque tick).</p>
 */
public final class DuelSession {
    public static final String E_NOT_DUELIST = "ygocraft.duel.error.not_a_duelist";
    public static final String E_STALE = "ygocraft.duel.error.stale_action";
    public static final String E_OVER = "ygocraft.duel.error.duel_over";
    /** 2v2 : seul le Duelliste actif de chaque équipe agit (règle Tag Duel OCG). */
    public static final String E_PARTNER_ACTIVE = "ygocraft.duel.error.partner_active";
    public static final String REASON_TIMEOUT = "timeout";
    public static final String REASON_CANCELLED = "cancelled";

    public record Outbound(UUID to, Message.S2C message) {}

    /** Délais en ticks serveur (20 ticks = 1 s). */
    public record Timeouts(int turnTicks, int responseTicks, int maxStrikes) {
        public static final Timeouts STANDARD = new Timeouts(180 * 20, 30 * 20, 3);
    }

    private final String id;
    private final UUID[] seats;                                  // camp → joueur (1v1) ; en 2v2 : siège 0 de chaque équipe
    private final UUID[][] members;                              // camp → Duellistes (1 en 1v1, 2 en 2v2, dans l'ordre de jeu)
    private final List<String> names;
    private final List<String> memberNames;                      // 2v2 : les 4 noms ; vide en 1v1
    private final String[] seatTags = {"", ""};
    private final DuelEngine engine;
    private final Timeouts timeouts;
    private final Set<UUID> spectators = new LinkedHashSet<>();
    private final int[] strikes = new int[2];
    private int seq;
    private long deadlineTick;
    private boolean closed;

    public DuelSession(String id, UUID player0, UUID player1, List<String> names, DuelEngine engine, Timeouts timeouts) {
        this.id = id;
        this.seats = new UUID[]{player0, player1};
        this.members = new UUID[][]{{player0}, {player1}};
        this.memberNames = List.of();
        this.names = List.copyOf(names);
        this.engine = engine;
        this.timeouts = timeouts;
    }

    /**
     * Duel en 2 contre 2 (docs/TAG_DUEL.md) : {@code team0} / {@code team1} = 2 joueurs chacun, dans l'ordre de jeu
     * (le premier joue le premier tour de son équipe). {@code memberNames} = les 4 noms dans le même ordre (équipe 0 puis
     * équipe 1) ; le libellé de chaque équipe est « A & B ».
     */
    public DuelSession(String id, List<UUID> team0, List<UUID> team1, List<String> memberNames, DuelEngine engine, Timeouts timeouts) {
        if (team0.size() != 2 || team1.size() != 2 || memberNames.size() != 4) throw new IllegalArgumentException("2 joueurs par équipe");
        this.id = id;
        this.seats = new UUID[]{team0.getFirst(), team1.getFirst()};
        this.members = new UUID[][]{team0.toArray(UUID[]::new), team1.toArray(UUID[]::new)};
        this.memberNames = List.copyOf(memberNames);
        this.names = List.of(memberNames.get(0) + " & " + memberNames.get(1), memberNames.get(2) + " & " + memberNames.get(3));
        this.engine = engine;
        this.timeouts = timeouts;
    }

    /** Tous les Duellistes (2 en 1v1, 4 en 2v2). */
    public List<UUID> duelists() {
        List<UUID> out = new ArrayList<>();
        for (UUID[] team : members) out.addAll(List.of(team));
        return out;
    }

    /** Le Duelliste qui joue pour ce camp en ce moment (2v2 : le joueur actif de l'équipe). */
    public UUID activeMember(int camp) {
        UUID[] team = members[camp];
        return team.length == 1 ? team[0] : team[engine.state().player(camp).activeSeat()];
    }

    public boolean isTag() { return members[0].length == 2; }

    public String id() { return id; }
    public int seq() { return seq; }
    public boolean isClosed() { return closed; }
    public DuelEngine engine() { return engine; }
    public Set<UUID> spectators() { return Set.copyOf(spectators); }

    /** Résumé public d'un duel en cours (liste des duels, sans aucune information cachée). */
    /** Étiquette affichée à côté du nom d'une place (clé de traduction, ex. niveau du bot) ; à poser avant {@link #start}. */
    public void setSeatTag(int seat, String translationKey) { seatTags[seat] = translationKey == null ? "" : translationKey; }

    public record Summary(String id, List<String> names, int turn, int lifePoints0, int lifePoints1, int spectators, boolean closed) {}

    public Summary summary() {
        var st = engine.state();
        return new Summary(id, names, st.turnNumber(), st.player(0).lifePoints(), st.player(1).lifePoints(),
                spectators.size(), closed);
    }

    public List<String> names() { return names; }

    /** 0/1 pour un duelliste, -1 sinon. */
    public int seatOf(UUID player) {
        for (int camp = 0; camp < 2; camp++)
            for (UUID u : members[camp]) if (u.equals(player)) return camp;
        return DuelView.SPECTATOR;
    }

    // ------------------------------------------------------------------ enregistrement (replay)

    private final List<com.ygocraft.core.replay.Replay.Step> steps = new ArrayList<>();
    private List<DuelDeck> replayDecks = List.of();
    private int replayFirst;

    /** Seul chemin vers le moteur : chaque action soumise est enregistrée. */
    private SubmitResult play(int player, Action action) {
        SubmitResult r = engine.submit(player, action);
        steps.add(new com.ygocraft.core.replay.Replay.Step(player, action,
                com.ygocraft.core.replay.Replay.check(engine.viewFor(0), engine.viewFor(1))));
        return r;
    }

    /** Le duel tel qu'enregistré, pour le joueur du camp {@code viewer}. */
    public com.ygocraft.core.replay.Replay replay(int viewer, String modVersion, long savedAt, long seed,
                                                  com.ygocraft.engine.DuelConfig config) {
        return new com.ygocraft.core.replay.Replay(modVersion, savedAt, viewer, seed, config.startingLp(), config.startingHand(),
                replayFirst, names, memberNames, replayDecks, steps, engine.state().winner(), engine.state().turnNumber());
    }

    // ------------------------------------------------------------------ cycle de vie

    public List<Outbound> start(DuelDeck deck0, DuelDeck deck1, int firstPlayer, long nowTick) {
        replayDecks = List.of(deck0, deck1);
        replayFirst = firstPlayer;
        List<DuelEvent> events = engine.start(deck0, deck1, firstPlayer);
        return opened(events, nowTick);
    }

    /** 2v2 : un Deck par Duelliste, dans l'ordre des équipes passées au constructeur. */
    public List<Outbound> startTag(List<DuelDeck> team0, List<DuelDeck> team1, int firstPlayer, long nowTick) {
        replayDecks = java.util.stream.Stream.concat(team0.stream(), team1.stream()).toList();
        replayFirst = firstPlayer;
        return opened(engine.startTag(team0, team1, firstPlayer), nowTick);
    }

    private List<Outbound> opened(List<DuelEvent> events, long nowTick) {
        List<Outbound> out = new ArrayList<>();
        for (int s = 0; s < 2; s++)
            for (UUID u : members[s]) out.add(new Outbound(u, new DuelOpened(id, s, names, List.of(seatTags), memberNames)));
        out.addAll(broadcast(events, nowTick));
        return out;
    }

    public List<Outbound> addSpectator(UUID player, long nowTick) {
        if (seatOf(player) >= 0 || !spectators.add(player)) return List.of();
        return List.of(
                new Outbound(player, new DuelOpened(id, DuelView.SPECTATOR, names, List.of(seatTags), memberNames)),
                new Outbound(player, new DuelSnapshot(id, seq, engine.viewFor(DuelView.SPECTATOR), List.of())),
                new Outbound(player, prompt(DuelView.SPECTATOR, engine.pendingDecision(), nowTick)));
    }

    public void removeSpectator(UUID player) { spectators.remove(player); }

    // ------------------------------------------------------------------ déconnexion / reconnexion

    private final Set<UUID> absent = new java.util.HashSet<>();

    /** Duelliste déconnecté : le moteur n'agit plus à sa place à l'expiration des délais (le mod gère le délai de grâce). */
    public void markAbsent(UUID player) {
        if (seatOf(player) >= 0) absent.add(player);
    }

    public boolean isAbsent(UUID player) { return absent.contains(player); }

    /**
     * Le duelliste revient : il reçoit l'ouverture de l'écran, l'état complet (filtré pour lui) et l'invite en cours ;
     * le délai de la décision en attente repart de zéro.
     */
    public List<Outbound> resync(UUID player, long nowTick) {
        int seat = seatOf(player);
        if (seat < 0 || closed) return List.of();
        absent.remove(player);
        PendingDecision d = engine.pendingDecision();
        deadlineTick = nowTick + (d instanceof PendingDecision.OpenGameState ? timeouts.turnTicks() : timeouts.responseTicks());
        return List.of(
                new Outbound(player, new DuelOpened(id, seat, names, List.of(seatTags), memberNames)),
                new Outbound(player, new DuelSnapshot(id, seq, engine.viewFor(seat), List.of())),
                new Outbound(player, promptFor(player, seat, d, nowTick)));
    }

    /** Abandon forcé (déconnexion prolongée, sortie de portée du Duel Disk…). */
    public List<Outbound> forfeit(UUID player, long nowTick) {
        int seat = seatOf(player);
        if (seat < 0 || closed) return List.of();
        return broadcast(play(seat, new Action.Surrender()).events(), nowTick);
    }

    /** Duel arrêté sans vainqueur (API {@code cancelDuel}) : les écrans se ferment, le moteur n'est plus sollicité. */
    public List<Outbound> cancel() {
        if (closed) return List.of();
        closed = true;
        DuelClosed msg = new DuelClosed(id, -1, "ygocraft.duel.end." + REASON_CANCELLED);
        List<Outbound> out = new ArrayList<>();
        for (UUID u : duelists()) out.add(new Outbound(u, msg));
        for (UUID u : spectators) out.add(new Outbound(u, msg));
        return out;
    }

    // ------------------------------------------------------------------ actions

    public List<Outbound> handle(UUID from, DuelActionMsg msg, long nowTick) {
        int seat = seatOf(from);
        if (seat < 0) return List.of(new Outbound(from, new ActionRejected(id, seq, E_NOT_DUELIST)));
        if (closed) return List.of(new Outbound(from, new ActionRejected(id, seq, E_OVER)));
        if (msg.expectedSeq() != seq) return List.of(new Outbound(from, new ActionRejected(id, seq, E_STALE)));
        if (!from.equals(activeMember(seat))) return List.of(new Outbound(from, new ActionRejected(id, seq, E_PARTNER_ACTIVE)));

        PendingDecision asked = engine.pendingDecision();
        SubmitResult r = play(seat, msg.action());
        if (!r.accepted()) {
            ActionRejected no = new ActionRejected(id, seq, r.errorKey());
            // un choix refusé (l'écran l'a déjà fermé) ou un coût refusé (activation annulée) : on renvoie l'invite réelle
            if (!(msg.action() instanceof Action.Select || msg.action() instanceof Action.Discard)
                    && asked.equals(engine.pendingDecision())) return List.of(new Outbound(from, no));
            long deadline = deadlineTick;                                  // sans rallonger le temps de réflexion
            List<Outbound> out = new ArrayList<>(broadcast(List.of(), nowTick));
            deadlineTick = deadline;
            out.add(new Outbound(from, no));                               // après l'invite, pour que l'erreur reste affichée
            return out;
        }
        strikes[seat] = 0;
        return broadcast(r.events(), nowTick);
    }

    /** À appeler chaque tick (coût négligeable : une comparaison). Gère les délais dépassés. */
    public List<Outbound> tick(long nowTick) {
        if (closed || nowTick < deadlineTick) return List.of();
        PendingDecision d = engine.pendingDecision();
        int p = d.player();
        if (p < 0) return List.of();
        if (absent.contains(activeMember(p))) return List.of();   // déconnecté : on attend son retour (ou l'abandon après le délai de grâce)
        SubmitResult r;
        if (++strikes[p] >= timeouts.maxStrikes()) {
            r = play(p, new Action.Surrender());
        } else {
            var suggested = engine.pendingSuggestedSelection();
            r = play(p, suggested != null && d instanceof PendingDecision.SelectCards ? new Action.Select(suggested) : defaultAction(d));
            if (!r.accepted()) r = play(p, new Action.Pass());
            if (!r.accepted()) r = play(p, new Action.Surrender());   // garde-fou : jamais de duel bloqué
        }
        return broadcast(r.events(), nowTick);
    }

    /** Action « la plus neutre » quand un joueur ne répond pas. */
    private static Action defaultAction(PendingDecision d) {
        return switch (d) {
            case PendingDecision.RespondWindow w -> new Action.Pass();
            case PendingDecision.OpenGameState o -> new Action.NextPhase();
            case PendingDecision.PlaceTrigger t -> t.optional()
                    ? new Action.Pass()
                    : new Action.Activate(t.trigger().uid(), t.trigger().effectKey(),
                    t.trigger().targetCandidates().subList(0, Math.min(t.trigger().minTargets(), t.trigger().targetCandidates().size())));
            case PendingDecision.DiscardExcess x ->                 // délai écoulé : on défausse les dernières cartes piochées
                    new Action.Discard(x.handUids().subList(x.handUids().size() - x.count(), x.handUids().size()));
            case PendingDecision.SelectCards x -> new Action.Select(x.candidates().subList(0, x.min()));
            case PendingDecision.DuelOver o -> new Action.Pass();
        };
    }

    // ------------------------------------------------------------------ diffusion

    /**
     * Option serveur {@code duel.auto_pass_no_response} : si le joueur qui doit répondre n'a AUCUNE carte
     * activable, on passe pour lui tout de suite (pas d'invite inutile à chaque action).
     * Contrepartie assumée : l'adversaire peut en déduire qu'il n'avait pas de réponse.
     */
    public void setAutoPassWhenNoResponse(boolean enabled) { this.autoPassNoResponse = enabled; }

    private java.util.function.Consumer<List<DuelEvent>> eventListener = ev -> {};

    /** Observateur des événements du duel (ex. événement API {@code DUEL_ACTION}). */
    public void setEventListener(java.util.function.Consumer<List<DuelEvent>> listener) { this.eventListener = listener; }

    private boolean autoPassNoResponse;

    private List<DuelEvent> autoPass(List<DuelEvent> events) {
        if (!autoPassNoResponse) return events;
        List<DuelEvent> all = new ArrayList<>(events);
        for (int guard = 0; guard < 64; guard++) {
            if (!(engine.pendingDecision() instanceof PendingDecision.RespondWindow w) || !w.activatable().isEmpty()) break;
            SubmitResult r = play(w.player(), new Action.Pass());
            if (!r.accepted()) break;
            all.addAll(r.events());
        }
        return all;
    }

    private List<Outbound> broadcast(List<DuelEvent> rawEvents, long nowTick) {
        List<DuelEvent> events = autoPass(rawEvents);
        if (!events.isEmpty()) eventListener.accept(events);
        if (closed) return List.of();                             // annulé par un écouteur : plus rien à envoyer
        seq++;
        PendingDecision decision = engine.pendingDecision();
        deadlineTick = nowTick + (decision instanceof PendingDecision.OpenGameState ? timeouts.turnTicks() : timeouts.responseTicks());

        List<Outbound> out = new ArrayList<>();
        for (int s = 0; s < 2; s++) {
            DuelSnapshot snap = new DuelSnapshot(id, seq, engine.viewFor(s), events);   // vue du camp : partagée par l'équipe
            for (UUID u : members[s]) {
                out.add(new Outbound(u, snap));
                out.add(new Outbound(u, promptFor(u, s, decision, nowTick)));
            }
        }
        if (!spectators.isEmpty()) {
            DuelSnapshot spectatorSnap = new DuelSnapshot(id, seq, engine.viewFor(DuelView.SPECTATOR), events);
            DuelPrompt spectatorPrompt = prompt(DuelView.SPECTATOR, decision, nowTick);
            for (UUID u : spectators) {
                out.add(new Outbound(u, spectatorSnap));
                out.add(new Outbound(u, spectatorPrompt));
            }
        }
        if (decision instanceof PendingDecision.DuelOver over) {
            closed = true;
            DuelClosed msg = new DuelClosed(id, over.winner(), "ygocraft.duel.end." + over.reason());
            for (UUID u : duelists()) out.add(new Outbound(u, msg));
            for (UUID u : spectators) out.add(new Outbound(u, msg));
        }
        return out;
    }

    /**
     * Invite pour un observateur. Celui qui n'a pas la main reçoit WAIT sans aucune option :
     * il ne peut pas déduire si l'autre joueur a une carte activable.
     */
    /** 2v2 : le partenaire non actif ne joue pas ; il reçoit WAIT, comme un spectateur de son propre camp. */
    private DuelPrompt promptFor(UUID player, int camp, PendingDecision d, long nowTick) {
        if (!player.equals(activeMember(camp)) && !(d instanceof PendingDecision.DuelOver)) {
            int secondsLeft = (int) Math.max(0, (deadlineTick - nowTick) / 20);
            return new DuelPrompt(id, seq, PromptKind.WAIT, d.player(), null, false, List.of(), secondsLeft);
        }
        return prompt(camp, d, nowTick);
    }

    private DuelPrompt prompt(int viewer, PendingDecision d, long nowTick) {
        int secondsLeft = (int) Math.max(0, (deadlineTick - nowTick) / 20);
        if (d instanceof PendingDecision.DuelOver) {
            return new DuelPrompt(id, seq, PromptKind.OVER, -1, null, false, List.of(), 0);
        }
        int acting = d.player();
        if (viewer != acting) return new DuelPrompt(id, seq, PromptKind.WAIT, acting, null, false, List.of(), secondsLeft);
        return switch (d) {
            case PendingDecision.OpenGameState o ->
                    new DuelPrompt(id, seq, PromptKind.OPEN, acting, null, false, o.activatable(), secondsLeft);
            case PendingDecision.RespondWindow w ->
                    new DuelPrompt(id, seq, PromptKind.RESPOND, acting, w.trigger(), true, w.activatable(), secondsLeft);
            case PendingDecision.PlaceTrigger t ->
                    new DuelPrompt(id, seq, PromptKind.TRIGGER, acting, "trigger:" + t.trigger().uid(), t.optional(),
                            List.of(t.trigger()), secondsLeft);
            case PendingDecision.DiscardExcess x ->
                    new DuelPrompt(id, seq, PromptKind.DISCARD, acting, "discard:" + x.count(), false,
                            x.handUids().stream().map(u -> new PendingDecision.ActivatableEffect(u, "discard", x.count(), x.count(), List.of())).toList(),
                            secondsLeft);
            case PendingDecision.SelectCards x ->                   // pour SELECT : effectKey = ID de la carte montrée (0 = cachée)
                    new DuelPrompt(id, seq, PromptKind.SELECT, acting, x.promptKey(), false,
                            java.util.stream.IntStream.range(0, x.candidates().size())
                                    .mapToObj(i -> new PendingDecision.ActivatableEffect(x.candidates().get(i),
                                            x.isOption() ? "opt:" + x.optionKeys().get(i)          // choix d'option : bouton
                                                    : Long.toString(x.shownIds().get(i)), x.min(), x.max(), List.of())).toList(),
                            secondsLeft);
            case PendingDecision.DuelOver o -> throw new IllegalStateException();
        };
    }
}
