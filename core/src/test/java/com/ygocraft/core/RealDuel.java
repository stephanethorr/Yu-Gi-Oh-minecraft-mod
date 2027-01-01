package com.ygocraft.core;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.SubmitResult;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Duel de test avec les VRAIES données (fichiers JSON des extensions) et les VRAIS scripts, joué comme dans le jeu :
 * les activations passent par ce que le moteur propose au client ({@link DuelEngine#activatable}, cibles surlignées),
 * chaque action est vérifiée et tous les événements sont gardés.
 */
final class RealDuel {
    static final String[] SETS = {"lob", "mrd", "mrl", "psv", "lon", "lod", "pgd", "mfc", "dcr", "ioc", "ast", "sod", "rds", "fet", "tlm", "crv", "een", "soi", "eoj", "potd", "cdip", "ston", "fotb", "taev", "glas", "ptdn", "lodt", "tdgs", "csoc", "crms", "rgbt", "anpr", "sovr", "abpf", "tshd", "drev", "stbl", "dp10", "stor", "ha04", "exvc", "dp11", "dt05", "genf", "dt05b", "phsw", "ha05", "orcs", "dt06", "gaov", "dt06c", "ha06", "redu", "dt07", "abyr", "cblz", "dt07b", "ha07", "ltgy", "numh", "jotl", "shsp", "lval", "drlg", "prio", "duea", "nech", "sece", "thsf", "wsup", "cros", "dpbc", "drl2", "core", "hsrd", "docs", "bosh", "wira", "mil1", "shvi"};
    private static InMemoryCardCatalog catalog;
    private static CardScriptRegistry scripts;

    static synchronized InMemoryCardCatalog catalog() {
        if (catalog == null) {
            try {
                catalog = LobDataAndBotTest.loadSets(LobDataAndBotTest.withSpecials(SETS));
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        }
        return catalog;
    }

    static synchronized CardScriptRegistry scripts() {
        if (scripts == null) {
            scripts = new CardScriptRegistry();
            LobScripts.registerAll(scripts);
            com.ygocraft.cards.mrd.MrdScripts.registerAll(scripts);
            com.ygocraft.cards.mrl.MrlScripts.registerAll(scripts);
            com.ygocraft.cards.psv.PsvScripts.registerAll(scripts);
            com.ygocraft.cards.lon.LonScripts.registerAll(scripts);
            com.ygocraft.cards.lod.LodScripts.registerAll(scripts);
            com.ygocraft.cards.pgd.PgdScripts.registerAll(scripts);
            com.ygocraft.cards.mfc.MfcScripts.registerAll(scripts);
            com.ygocraft.cards.dcr.DcrScripts.registerAll(scripts);
            com.ygocraft.cards.ioc.IocScripts.registerAll(scripts);
            com.ygocraft.cards.ast.AstScripts.registerAll(scripts);
            com.ygocraft.cards.sod.SodScripts.registerAll(scripts);
            com.ygocraft.cards.rds.RdsScripts.registerAll(scripts);
            com.ygocraft.cards.fet.FetScripts.registerAll(scripts);
            com.ygocraft.cards.tlm.TlmScripts.registerAll(scripts);
            com.ygocraft.cards.crv.CrvScripts.registerAll(scripts);
            com.ygocraft.cards.een.EenScripts.registerAll(scripts);
            com.ygocraft.cards.soi.SoiScripts.registerAll(scripts);
            com.ygocraft.cards.eoj.EojScripts.registerAll(scripts);
            com.ygocraft.cards.potd.PotdScripts.registerAll(scripts);
            com.ygocraft.cards.cdip.CdipScripts.registerAll(scripts);
            com.ygocraft.cards.ston.StonScripts.registerAll(scripts);
            com.ygocraft.cards.fotb.FotbScripts.registerAll(scripts);
            com.ygocraft.cards.taev.TaevScripts.registerAll(scripts);
            com.ygocraft.cards.glas.GlasScripts.registerAll(scripts);
            com.ygocraft.cards.ptdn.PtdnScripts.registerAll(scripts);
            com.ygocraft.cards.lodt.LodtScripts.registerAll(scripts);
            com.ygocraft.cards.tdgs.TdgsScripts.registerAll(scripts);
            com.ygocraft.cards.csoc.CsocScripts.registerAll(scripts);
            com.ygocraft.cards.fusion.FusionScripts.register(scripts);
            com.ygocraft.cards.special.SpecialScripts.registerAll(scripts);
            com.ygocraft.cards.crms.CrmsScripts.registerAll(scripts);
            com.ygocraft.cards.rgbt.RgbtScripts.registerAll(scripts);
            com.ygocraft.cards.anpr.AnprScripts.registerAll(scripts);
            com.ygocraft.cards.sovr.SovrScripts.registerAll(scripts);
            com.ygocraft.cards.abpf.AbpfScripts.registerAll(scripts);
            com.ygocraft.cards.tshd.TshdScripts.registerAll(scripts);
            com.ygocraft.cards.drev.DrevScripts.registerAll(scripts);
            com.ygocraft.cards.stbl.StblScripts.registerAll(scripts);
            com.ygocraft.cards.dp10.Dp10Scripts.registerAll(scripts);
            com.ygocraft.cards.stor.StorScripts.registerAll(scripts);
            com.ygocraft.cards.ha04.Ha04Scripts.registerAll(scripts);
            com.ygocraft.cards.exvc.ExvcScripts.registerAll(scripts);
            com.ygocraft.cards.dp11.Dp11Scripts.registerAll(scripts);
            com.ygocraft.cards.dt05.Dt05Scripts.registerAll(scripts);
            com.ygocraft.cards.genf.GenfScripts.registerAll(scripts);
            com.ygocraft.cards.dt05b.Dt05bScripts.registerAll(scripts);
            com.ygocraft.cards.phsw.PhswScripts.registerAll(scripts);
            com.ygocraft.cards.ha05.Ha05Scripts.registerAll(scripts);
            com.ygocraft.cards.orcs.OrcsScripts.registerAll(scripts);
            com.ygocraft.cards.dt06.Dt06Scripts.registerAll(scripts);
            com.ygocraft.cards.gaov.GaovScripts.registerAll(scripts);
            com.ygocraft.cards.dt06c.Dt06cScripts.registerAll(scripts);
            com.ygocraft.cards.ha06.Ha06Scripts.registerAll(scripts);
            com.ygocraft.cards.redu.ReduScripts.registerAll(scripts);
            com.ygocraft.cards.dt07.Dt07Scripts.registerAll(scripts);
            com.ygocraft.cards.abyr.AbyrScripts.registerAll(scripts);
            com.ygocraft.cards.cblz.CblzScripts.registerAll(scripts);
            com.ygocraft.cards.dt07b.Dt07bScripts.registerAll(scripts);
            com.ygocraft.cards.ha07.Ha07Scripts.registerAll(scripts);
            com.ygocraft.cards.ltgy.LtgyScripts.registerAll(scripts);
            com.ygocraft.cards.numh.NumhScripts.registerAll(scripts);
            com.ygocraft.cards.jotl.JotlScripts.registerAll(scripts);
            com.ygocraft.cards.shsp.ShspScripts.registerAll(scripts);
            com.ygocraft.cards.lval.LvalScripts.registerAll(scripts);
            com.ygocraft.cards.drlg.DrlgScripts.registerAll(scripts);
            com.ygocraft.cards.prio.PrioScripts.registerAll(scripts);
            com.ygocraft.cards.duea.DueaScripts.registerAll(scripts);
            com.ygocraft.cards.nech.NechScripts.registerAll(scripts);
            com.ygocraft.cards.sece.SeceScripts.registerAll(scripts);
            com.ygocraft.cards.thsf.ThsfScripts.registerAll(scripts);
            com.ygocraft.cards.wsup.WsupScripts.registerAll(scripts);
            com.ygocraft.cards.cros.CrosScripts.registerAll(scripts);
            com.ygocraft.cards.dpbc.DpbcScripts.registerAll(scripts);
            com.ygocraft.cards.drl2.Drl2Scripts.registerAll(scripts);
            com.ygocraft.cards.core.CoreScripts.registerAll(scripts);
            com.ygocraft.cards.hsrd.HsrdScripts.registerAll(scripts);
            com.ygocraft.cards.docs.DocsScripts.registerAll(scripts);
            com.ygocraft.cards.bosh.BoshScripts.registerAll(scripts);
            com.ygocraft.cards.wira.WiraScripts.registerAll(scripts);
            com.ygocraft.cards.mil1.Mil1Scripts.registerAll(scripts);
            com.ygocraft.cards.shvi.ShviScripts.registerAll(scripts);
        }
        return scripts;
    }

    /** Carte des données réelles, par son nom anglais exact. */
    private static java.util.Map<String, CardData> byName;

    static synchronized CardData card(String name) {
        if (byName == null) byName = catalog().all().stream().collect(java.util.stream.Collectors.toMap(CardData::name, c -> c, (a, b) -> a));
        CardData c = byName.get(name);
        if (c == null) throw new AssertionError("carte absente des données : " + name);
        return c;
    }

    final DuelEngine e;
    final List<DuelEvent> log = new ArrayList<>();

    RealDuel(long seed) {
        CardData filler = card("Beaver Warrior");
        e = new DuelEngine(catalog(), scripts(), DuelConfig.STANDARD, seed);
        List<Long> deck = Collections.nCopies(40, filler.id());
        log.addAll(e.start(new DuelDeck(deck, List.of()), new DuelDeck(deck, List.of()), 0));
    }

    RealDuel() { this(7L); }

    /** Enveloppe un moteur déjà démarré (ex. par une {@link com.ygocraft.core.duel.DuelSession}) pour la mise en place. */
    RealDuel(DuelEngine started) { e = started; }

    /** Deck de 40 Beaver Warrior (cartes de remplissage). */
    static DuelDeck fillerDeck() { return new DuelDeck(Collections.nCopies(40, card("Beaver Warrior").id()), List.of()); }

    // ------------------------------------------------------------------ mise en place

    CardInstance hand(String name, int p) { return e.state().createCard(card(name), p, ZoneType.HAND); }

    /** Carte ajoutée au FOND du Deck (on pioche par le dessus : la première de la liste). */
    CardInstance deck(String name, int p) { return e.state().createCard(card(name), p, ZoneType.DECK); }

    CardInstance grave(String name, int p) {
        CardInstance c = hand(name, p);
        e.state().moveCard(c, ZoneType.GRAVEYARD, p, -1);
        return c;
    }

    CardInstance banished(String name, int p) {
        CardInstance c = hand(name, p);
        e.state().moveCard(c, ZoneType.BANISHED, p, -1);
        return c;
    }

    /** Monstre face recto en Attaque, posé lors d'un tour précédent. */
    CardInstance monster(String name, int p) { return monster(name, p, BattlePosition.FACE_UP_ATTACK); }

    CardInstance monster(String name, int p, BattlePosition pos) {
        CardInstance c = hand(name, p);
        int seq = e.state().player(p).freeMonsterZone();
        assertTrue(seq >= 0, "zone Monstre libre");
        e.state().moveCard(c, ZoneType.MONSTER_ZONE, p, seq);
        c.setPosition(pos);
        c.setTurnPlaced(0);
        return c;
    }

    /** Magie/Piège Posé(e) face verso lors d'un tour précédent (donc activable maintenant). */
    CardInstance setCard(String name, int p) {
        CardInstance c = hand(name, p);
        e.state().moveCard(c, ZoneType.SPELL_TRAP_ZONE, p, e.state().player(p).freeSpellTrapZone());
        c.setFaceUp(false);
        c.setTurnPlaced(0);
        return c;
    }

    /** Équipe {@code holder} avec cette Magie activée depuis la main du joueur {@code p}. */
    /** Place des cartes (créées pour l'occasion) sous un Xyz, comme Matériels. */
    void materials(CardInstance xyz, String... names) {
        for (String n : names) e.state().moveCard(hand(n, xyz.controller()), ZoneType.OVERLAY, xyz.controller(), xyz.uid);
    }

    CardInstance equip(String name, int p, CardInstance holder) {
        CardInstance c = hand(name, p);
        activate(p, c, holder);
        settle();
        assertEquals(holder.uid, c.equippedToUid(), name + " équipée");
        return c;
    }

    /** Monstre déjà en jeu et « Invoqué correctement » (Synchro, Fusion, Rituel : ressuscitable). */
    CardInstance summonedMonster(String name, int p) {
        CardInstance c = monster(name, p);
        c.markProperlySummoned();
        return c;
    }

    // ------------------------------------------------------------------ actions

    /** Passe les fenêtres de l'autre joueur jusqu'à celle de {@code p}. */
    void windowFor(int p) {
        for (int i = 0; i < 10; i++) {
            if (!(e.pendingDecision() instanceof PendingDecision.RespondWindow w)) fail("pas de fenêtre pour " + p + " : " + e.pendingDecision());
            else if (w.player() == p) return;
            else ok(w.player(), new Action.Pass());
        }
    }

    /** Passe les fenêtres et place les déclencheurs obligatoires jusqu'à une question, puis répond avec ces cartes. */
    void choose(CardInstance... picks) {
        for (int i = 0; i < 40 && !(e.pendingDecision() instanceof PendingDecision.SelectCards); i++) settleOne();
        var q = (PendingDecision.SelectCards) e.pendingDecision();
        ok(q.player(), new Action.Select(java.util.Arrays.stream(picks).map(x -> x.uid).toList()));
    }

    SubmitResult submit(int p, Action a) {
        SubmitResult r = e.submit(p, a);
        if (r.accepted()) log.addAll(r.events());
        return r;
    }

    void ok(int p, Action a) {
        SubmitResult r = submit(p, a);
        assertTrue(r.accepted(), () -> "refusé : " + a + " → " + r.errorKey() + " ; décision : " + e.pendingDecision());
    }

    /** Ce que le client propose pour cette carte (le joueur ne peut cliquer que là-dessus). */
    Optional<ActivatableEffect> offer(int p, CardInstance c) { return offer(p, c, null); }

    Optional<ActivatableEffect> offer(int p, CardInstance c, String key) {
        return e.activatable(p).stream().filter(a -> a.uid() == c.uid && (key == null || a.effectKey().equals(key))).findFirst();
    }

    boolean canUse(int p, CardInstance c) { return offer(p, c).isPresent(); }

    /** Active comme le client : l'effet doit être proposé, et chaque cible doit faire partie des cibles surlignées. */
    void activate(int p, CardInstance c, CardInstance... targets) { activate(p, c, null, targets); }

    void activate(int p, CardInstance c, String key, CardInstance... targets) {
        ActivatableEffect a = offer(p, c, key).orElseThrow(() -> new AssertionError("non proposé au joueur " + p + " : " + c
                + " ; décision : " + e.pendingDecision()));
        List<Integer> uids = java.util.Arrays.stream(targets).map(t -> t.uid).toList();
        for (int u : uids) assertTrue(a.targetCandidates().contains(u), "cible non surlignée par le client : " + e.state().card(u));
        assertTrue(uids.size() >= a.minTargets() && uids.size() <= a.maxTargets(), "nombre de cibles");
        ok(p, new Action.Activate(c.uid, a.effectKey(), uids));
    }

    /** Les deux joueurs passent jusqu'à ce que la chaîne/fenêtre soit finie (déclencheurs : voir {@link #triggers}). */
    void passAll() {
        for (int i = 0; i < 100; i++) {
            if (e.pendingDecision() instanceof PendingDecision.RespondWindow w) ok(w.player(), new Action.Pass());
            else return;
        }
        fail("fenêtres de réponse sans fin");
    }

    /** Passe jusqu'à ce que la chaîne soit résolue, sans aller plus loin (l'attaque ou la phase en cours reste en suspens). */
    void resolveChain() {
        while (!e.state().chain().isEmpty() && e.pendingDecision() instanceof PendingDecision.RespondWindow w) ok(w.player(), new Action.Pass());
    }

    /** Fait tout ce qui est automatique : passe, place les déclencheurs obligatoires (1res cibles), refuse les optionnels. */
    void settle() {
        for (int i = 0; i < 200; i++) {
            PendingDecision d = e.pendingDecision();
            switch (d) {
                case PendingDecision.RespondWindow w -> ok(w.player(), new Action.Pass());
                case PendingDecision.PlaceTrigger t -> {
                    if (t.optional()) ok(t.player(), new Action.Pass());
                    else ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(),
                            t.trigger().targetCandidates().subList(0, t.trigger().minTargets())));
                }
                case PendingDecision.SelectCards x -> ok(x.player(), new Action.Select(x.candidates().subList(0, x.min())));
                case PendingDecision.DiscardExcess x -> ok(x.player(), new Action.Discard(x.handUids().subList(0, x.count())));
                default -> { return; }
            }
        }
        fail("le duel ne se stabilise pas : " + e.pendingDecision());
    }

    /** Avance (en passant tout, sans attaquer) jusqu'à cette phase de ce tour. */
    void advanceTo(int turn, Phase phase) {
        for (int i = 0; i < 400; i++) {
            PendingDecision d = e.pendingDecision();
            boolean there = e.state().turnNumber() == turn && e.state().phase() == phase;
            if (there && (d instanceof PendingDecision.OpenGameState
                    || (d instanceof PendingDecision.RespondWindow w && w.player() == e.state().turnPlayer()))) return;
            if (d instanceof PendingDecision.OpenGameState) ok(e.state().turnPlayer(), new Action.NextPhase());
            else if (d instanceof PendingDecision.DuelOver) fail("duel terminé avant le tour " + turn + " : " + d);
            else {
                int before = log.size();
                settleOne();
                assertTrue(log.size() >= before);
            }
        }
        fail("phase " + phase + " du tour " + turn + " jamais atteinte (tour " + e.state().turnNumber() + " " + e.state().phase() + ")");
    }

    void settleOneForTest() { settleOne(); }

    /** Passe phases et fenêtres jusqu'à la prochaine question de carte (sans y répondre). */
    void toQuestion() {
        for (int i = 0; i < 50 && !(e.pendingDecision() instanceof PendingDecision.SelectCards); i++)
            if (e.pendingDecision() instanceof PendingDecision.OpenGameState) ok(e.state().turnPlayer(), new Action.NextPhase());
            else settleOne();
        assertTrue(e.pendingDecision() instanceof PendingDecision.SelectCards, "aucune question");
    }

    /** Règle le duel pas à pas (fenêtres passées, déclencheurs obligatoires placés) jusqu'à ce que {@code c} soit proposée à {@code p}
     *  (Piège « When … » : ne PAS appeler settle() avant, il passerait la fenêtre). */
    void untilOffered(int p, CardInstance c) {
        for (int i = 0; i < 200 && !canUse(p, c); i++)                  // passe aussi les phases (Standby suivante…)
            if (e.pendingDecision() instanceof PendingDecision.OpenGameState) ok(e.state().turnPlayer(), new Action.NextPhase());
            else settleOne();
        assertTrue(canUse(p, c), "jamais proposée : " + c);
    }

    /** Avance (SANS refuser les déclencheurs optionnels, contrairement à {@link #advanceTo}) jusqu'à ce que {@code c} ait un déclencheur à placer. */
    /** Attend le déclencheur de {@code c} et l'active avec ces cibles (au lieu de toTrigger + PlaceTrigger + ok). */
    void trigger(CardInstance c, CardInstance... targets) {
        toTrigger(c);
        var t = (PendingDecision.PlaceTrigger) decision();
        ok(t.player(), new Action.Activate(c.uid, t.trigger().effectKey(), java.util.Arrays.stream(targets).map(x -> x.uid).toList()));
    }

    void toTrigger(CardInstance c) {
        for (int i = 0; i < 400; i++) {
            var x = decision();
            if (x instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == c.uid) return;
            if (x instanceof PendingDecision.OpenGameState) ok(e.state().turnPlayer(), new Action.NextPhase());
            else settleOne();
        }
        fail("déclencheur jamais proposé pour " + c);
    }

    private void settleOne() {
        PendingDecision d = e.pendingDecision();
        switch (d) {
            case PendingDecision.RespondWindow w -> ok(w.player(), new Action.Pass());
            case PendingDecision.PlaceTrigger t -> {
                if (t.optional()) ok(t.player(), new Action.Pass());
                else ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(),
                        t.trigger().targetCandidates().subList(0, t.trigger().minTargets())));
            }
            case PendingDecision.SelectCards x -> ok(x.player(), new Action.Select(x.candidates().subList(0, x.min())));
            case PendingDecision.DiscardExcess x -> ok(x.player(), new Action.Discard(x.handUids().subList(0, x.count())));
            default -> fail("rien à régler : " + d);
        }
    }

    /** Va jusqu'au Battle Step de ce tour (fenêtres passées). */
    void toBattle(int turn) {
        advanceTo(turn, Phase.MAIN1);
        ok(e.state().turnPlayer(), new Action.NextPhase());
        for (int i = 0; i < 20 && !(e.pendingDecision() instanceof PendingDecision.OpenGameState); i++) settleOne();
        assertEquals(Phase.BATTLE, e.state().phase());
    }

    /** Fin du tour courant : avance à la Main Phase 1 du tour suivant (tout est passé, déclencheurs optionnels refusés). */
    void endTurn() { advanceTo(e.state().turnNumber() + 1, Phase.MAIN1); }

    /** Active, passe les fenêtres, puis répond à chaque question avec celles des {@code picks} qui sont candidates. */
    void activateAndPick(int p, CardInstance c, CardInstance... picks) {
        activate(p, c);
        passThenPick(picks);
    }

    /** Après une activation (avec cibles ou clé) : passe les fenêtres, puis répond aux questions avec {@code picks}. */
    void passThenPick(CardInstance... picks) {
        passAll();
        List<Integer> wanted = new ArrayList<>(java.util.Arrays.stream(picks).map(x -> x.uid).toList());
        for (int i = 0; i < 10 && e.pendingDecision() instanceof PendingDecision.SelectCards q; i++) {
            List<Integer> chosen = wanted.stream().filter(q.candidates()::contains).limit(q.max()).toList();
            assertTrue(chosen.size() >= q.min(), () -> "choix non prévus : " + q);
            wanted.removeAll(chosen);
            ok(q.player(), new Action.Select(chosen));
            passAll();
        }
        assertTrue(wanted.isEmpty(), () -> "jamais demandé : uid " + wanted);
    }

    /** Passe toutes les fenêtres ouvertes en vérifiant que {@code c} n'est proposée à aucune (« activation impossible »). */
    void assertNeverOffered(int p, CardInstance c) {
        for (int i = 0; i < 40; i++) {
            assertTrue(!canUse(p, c), () -> "proposée alors qu'elle ne devrait pas l'être : " + c);
            if (e.pendingDecision() instanceof PendingDecision.RespondWindow w) ok(w.player(), new Action.Pass());
            else return;
        }
        fail("fenêtres de réponse sans fin");
    }

    /** Invocation Synchro en Attaque ; refusée : le message dit les Niveaux, Tuners et zones des matériels. */
    void synchro(int p, CardInstance synchro, CardInstance... mats) {
        var r = submit(p, SynchroTest.summonOf(synchro, mats));
        assertTrue(r.accepted(), () -> "Synchro refusée (" + r.errorKey() + ") : " + whySynchro(synchro, mats));
        ok(p, new Action.Select(List.of(0)));
    }

    String whySynchro(CardInstance synchro, CardInstance... mats) {
        var out = new StringBuilder(synchro.data.name() + " (Niveau " + e.effectiveLevel(synchro) + ", " + synchro.zone() + ") « "
                + synchro.data.text().lines().findFirst().orElse("") + " » ; décision : " + e.pendingDecision());
        int sum = 0;
        for (CardInstance m : mats) {
            int level = e.effectiveLevel(m);
            sum += level;
            out.append("\n  ").append(m).append(" Niveau ").append(level).append(m.data.isMonster() && m.data.monster().isTuner() ? " Tuner " : " non-Tuner ")
                    .append(m.zone()).append(m.isFaceUp() ? "" : " face verso").append(" contrôlé par ").append(m.controller());
        }
        return out.append("\n  somme des Niveaux ").append(sum).toString();
    }

    // ------------------------------------------------------------------ lecture

    int lp(int p) { return e.state().player(p).lifePoints(); }
    int handSize(int p) { return e.state().player(p).hand().size(); }
    int graveSize(int p) { return e.state().player(p).graveyard().size(); }
    /** ATK actuelle (auras comprises) de la carte, relue par son uid (nouvelle incarnation après un déplacement). */
    int atk(CardInstance c) { return e.effectiveAtk(e.state().card(c.uid)); }
    /** Monstre de ce nom dans la zone Monstre du joueur, sinon null. */
    CardInstance onField(int p, String name) { return where(p, ZoneType.MONSTER_ZONE, c -> c.data.name().equals(name)).stream().findFirst().orElse(null); }

    PendingDecision decision() { return e.pendingDecision(); }

    <T extends DuelEvent> List<T> events(Class<T> type) {
        return log.stream().filter(type::isInstance).map(type::cast).toList();
    }

    List<CardInstance> where(int p, ZoneType z, Predicate<CardInstance> f) {
        return e.state().allCards().stream().filter(c -> c.owner == p && c.zone() == z && f.test(c)).toList();
    }
}
