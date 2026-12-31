package com.ygocraft.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.Message.DuelActionMsg;
import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.protocol.Message.DuelSnapshot;
import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Fuzz « joueur » : des bots qui jouent PAR LE PROTOCOLE et ne décident qu'avec {@link DuelView} et {@link DuelPrompt},
 * avec les cartes des lots E, F et G de BP01. Contrôles à chaque message : cibles surlignables (présentes dans la vue),
 * questions / options traduites en fr et en, boutons distincts, rien pour le joueur qui attend, aucune info cachée.
 */
class Bp01WireFuzzTest {
    static final Set<String> PROBLEMS = new TreeSet<>();
    private static final List<JsonObject> LANGS = new ArrayList<>();
    private static final Map<Long, CardData> BY_ID = new HashMap<>();

    static {
        try {
            for (String l : List.of("en_us", "fr_fr"))
                LANGS.add(JsonParser.parseString(Files.readString(Path.of("../mod/src/main/resources/assets/ygocraft/lang/" + l + ".json"))).getAsJsonObject());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        for (CardData c : RealDuel.catalog().all()) BY_ID.put(c.id(), c);
    }

    static void translated(String key, Object where) {
        if (key.startsWith("number:") || key.startsWith("card:")) return;             // affiché tel quel par l'écran (DuelScreen)
        if (key.startsWith("number:") || key.startsWith("card:")) return;   // rendus tels quels par l'écran
        for (JsonObject l : LANGS) if (!l.has(key)) PROBLEMS.add("clé non traduite : " + key + " (" + where + ")");
    }

    /** Un duel joué par deux clients. */
    static final class Bot {
        final UUID[] seats = {new UUID(0, 1), new UUID(0, 2)};
        final DuelEngine engine;
        final DuelSession session;
        final DuelView[] view = new DuelView[2];
        final DuelPrompt[] prompt = new DuelPrompt[2];
        final SplittableRandom rng;
        final long seed;
        String rejected;
        long tick = 1;

        Bot(long seed, DuelDeck a, DuelDeck b) {
            this.seed = seed;
            rng = new SplittableRandom(seed * 7919);
            engine = new DuelEngine(RealDuel.catalog(), RealDuel.scripts(), DuelConfig.STANDARD, seed);
            session = new DuelSession("wire", seats[0], seats[1], List.of("A", "B"), engine, DuelSession.Timeouts.STANDARD);
            session.setAutoPassWhenNoResponse(seed % 2 == 0);
            receive(session.start(a, b, (int) (seed % 2), 0));
        }

        void receive(List<DuelSession.Outbound> out) {
            for (var o : out) {
                Message.S2C m = (Message.S2C) ProtocolCodec.decode(ProtocolCodec.encode(o.message()));
                int seat = o.to().equals(seats[0]) ? 0 : 1;
                switch (m) {
                    case DuelSnapshot s -> view[seat] = s.view();
                    case DuelPrompt p -> prompt[seat] = p;
                    case Message.ActionRejected r -> rejected = r.errorKey();
                    default -> {}
                }
            }
        }

        boolean send(int seat, Action a) {
            rejected = null;
            receive(session.handle(seats[seat], new DuelActionMsg("wire", prompt[seat].seq(), a), tick++));
            if (rejected != null) translated(rejected, "refus " + a);
            return rejected == null;
        }

        CardData data(CardView c) { return c.hidden() ? null : BY_ID.get(c.cardId()); }

        String name(int seat, int uid) {
            return view[seat].cards().stream().filter(c -> c.uid() == uid).map(c -> c.hidden() ? "?" : data(c).name()).findFirst().orElse("uid " + uid);
        }

        void check(int seat) {
            DuelPrompt p = prompt[seat];
            DuelView v = view[seat];
            FocusFuzzTest.checkHidden(engine, seed, new AbstractList<>() {
                public String get(int i) { throw new IndexOutOfBoundsException(); }
                public int size() { return 0; }
                public boolean add(String s) { PROBLEMS.add(s); return true; }
            });
            if (p.kind() == PromptKind.WAIT) {
                if (!p.activatable().isEmpty()) PROBLEMS.add("seed " + seed + " : options révélées au joueur qui attend");
                return;
            }
            Set<Integer> visible = new HashSet<>();
            v.cards().forEach(c -> visible.add(c.uid()));
            if (p.kind() == PromptKind.SELECT) {
                translated(p.trigger(), "question");
                for (ActivatableEffect e : p.activatable())
                    if (e.effectKey().startsWith("opt:")) translated(e.effectKey().substring(4), p.trigger());
                return;
            }
            if (p.kind() == PromptKind.DISCARD) return;
            for (ActivatableEffect e : p.activatable()) {
                for (int t : e.targetCandidates())
                    if (!visible.contains(t)) PROBLEMS.add("seed " + seed + " : cible non surlignable (absente de la vue) pour " + name(seat, e.uid()) + " : " + engine.state().card(t) + " " + engine.state().card(t).zone() + " j" + engine.state().card(t).controller() + " vu par " + seat + " " + p.kind() + " " + e.effectKey() + " " + v.phase());
                if (p.activatable().stream().filter(x -> x.uid() == e.uid()).count() > 1) {
                    String key = e.effectKey().startsWith("borrowed_") ? "borrowed" : e.effectKey();
                    translated("ygocraft.ui.action.activate." + key, name(seat, e.uid()));
                    if (p.activatable().stream().filter(x -> x.uid() == e.uid() && x.effectKey().equals(e.effectKey())).count() > 1)
                        PROBLEMS.add("seed " + seed + " : deux boutons identiques pour " + name(seat, e.uid()) + " " + e.effectKey());
                }
            }
        }

        List<Integer> some(List<Integer> from, int min, int max) {
            List<Integer> pool = new ArrayList<>(from);
            int n = min + rng.nextInt(Math.max(1, Math.min(max, pool.size()) - min + 1));
            List<Integer> out = new ArrayList<>();
            while (out.size() < n && !pool.isEmpty()) out.add(pool.remove(rng.nextInt(pool.size())));
            return out;
        }

        boolean activate(int seat, ActivatableEffect e) {
            for (int i = 0; i < 600; i++) {
                List<Integer> t = some(e.targetCandidates(), e.minTargets(), e.maxTargets());
                if (send(seat, new Action.Activate(e.uid(), e.effectKey(), t))) return true;
                if (e.minTargets() == 1 && e.maxTargets() == 1)       // cible unique surlignée : elle doit passer
                    PROBLEMS.add("seed " + seed + " : cible surlignée refusée : " + name(seat, e.uid()) + " " + e.effectKey() + " -> " + name(seat, t.getFirst()) + " " + rejected);
            }
            PROBLEMS.add("seed " + seed + " : effet proposé mais toujours refusé : " + name(seat, e.uid()) + " " + e.effectKey() + " " + rejected);
            return false;
        }

        /** Une action, comme le ferait l'écran. Faux = plus rien ne passe. */
        boolean step() {
            int seat = prompt[0].kind() != PromptKind.WAIT ? 0 : 1;
            check(0);
            check(1);
            DuelPrompt p = prompt[seat];
            List<ActivatableEffect> acts = p.activatable();
            switch (p.kind()) {
                case SELECT, DISCARD -> {
                    List<Integer> uids = acts.stream().map(ActivatableEffect::uid).toList();
                    int min = acts.getFirst().minTargets(), max = acts.getFirst().maxTargets();
                    for (int i = 0; i < 400; i++) {
                        List<Integer> chosen = some(uids, min, max);
                        if (send(seat, p.kind() == PromptKind.SELECT ? new Action.Select(chosen) : new Action.Discard(chosen))) return true;
                        if (prompt[seat].kind() != p.kind()) return true;           // choix refusé : action annulée
                    }
                    PROBLEMS.add("seed " + seed + " : question sans réponse acceptée " + rejected + " " + acts.stream().map(x -> name(seat, x.uid())).toList());
                    return false;
                }
                case TRIGGER -> {
                    if (p.optional() && rng.nextInt(4) == 0) return send(seat, new Action.Pass());
                    return activate(seat, acts.getFirst());
                }
                case RESPOND -> {
                    if (!acts.isEmpty() && rng.nextInt(2) == 0) return activate(seat, acts.get(rng.nextInt(acts.size())));
                    return send(seat, new Action.Pass());
                }
                case OPEN -> { return open(seat, p); }
                default -> { return false; }
            }
        }

        boolean open(int seat, DuelPrompt p) {
            DuelView v = view[seat];
            if (!p.activatable().isEmpty() && rng.nextInt(2) == 0) return activate(seat, p.activatable().get(rng.nextInt(p.activatable().size())));
            List<CardView> mine = v.cards().stream().filter(c -> c.controller() == seat && !c.hidden()).toList();
            List<Integer> board = mine.stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE && c.faceUp()).map(CardView::uid).toList();
            List<Integer> theirs = v.cards().stream().filter(c -> c.controller() != seat && c.zone() == ZoneType.MONSTER_ZONE).map(CardView::uid).toList();
            boolean main = v.phase().startsWith("MAIN"), battle = v.phase().startsWith("BATTLE");
            for (int attempt = 0; attempt < 12 && !mine.isEmpty(); attempt++) {
                CardView c = mine.get(rng.nextInt(mine.size()));
                CardData d = data(c);
                Action a = null;
                boolean procedure = v.markersOf(c.uid()).stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE))
                        && v.markersOf(c.uid()).stream().noneMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE_BLOCKED));
                // l'écran laisse choisir chez soi, chez l'adversaire (Lava Golem) ou des deux côtés (Snowdust Dragon)
                int side = v.markersOf(c.uid()).stream().filter(m -> m.key().equals(DuelView.Marker.PROCEDURE)).mapToInt(DuelView.Marker::value).findFirst().orElse(0);
                List<Integer> pick = v.cards().stream().filter(x -> x.zone() == ZoneType.MONSTER_ZONE && (side == DuelView.Marker.PICK_BOTH
                        || (x.controller() == seat) != (side == DuelView.Marker.PICK_THEIRS || side == DuelView.Marker.PICK_THEIRS_OR_NONE))).map(CardView::uid).toList();
                if (main && procedure && (c.zone() == ZoneType.HAND || c.zone() == ZoneType.GRAVEYARD)) {
                    for (int mask = 0; mask < 1 << pick.size(); mask++) {   // tous les choix : au hasard on rate « 4 parmi 10 »
                        List<Integer> mats = new ArrayList<>();
                        for (int i = 0; i < pick.size(); i++) if ((mask >> i & 1) != 0) mats.add(pick.get(i));
                        if (send(seat, new Action.ProcedureSummon(c.uid(), mats, Action.ANY_ZONE))) return true;
                    }
                    PROBLEMS.add("seed " + seed + " : Invocation proposée mais refusée : " + d.name() + " (" + c.zone() + ") " + rejected);
                }
                else if (main && c.zone() == ZoneType.EXTRA_DECK && !board.isEmpty()) {
                    for (int i = 0; i < 30; i++) if (send(seat, new Action.ProcedureSummon(c.uid(), some(board, 1, 5), Action.ANY_ZONE))) return true;
                } else if (main && c.zone() == ZoneType.HAND && d.isMonster()) {
                    int tributes = d.monster().level() >= 7 ? 2 : d.monster().level() >= 5 ? 1 : 0;
                    List<Integer> t = some(mine.stream().filter(x -> x.zone() == ZoneType.MONSTER_ZONE).map(CardView::uid).toList(), tributes, tributes);
                    a = rng.nextInt(4) == 0 ? new Action.SetMonster(c.uid(), t, Action.ANY_ZONE) : new Action.NormalSummon(c.uid(), t, Action.ANY_ZONE);
                } else if (main && c.zone() == ZoneType.HAND) a = new Action.SetSpellTrap(c.uid());
                else if (main && c.zone() == ZoneType.MONSTER_ZONE && !c.faceUp()) a = new Action.FlipSummon(c.uid());
                else if (battle && c.zone() == ZoneType.MONSTER_ZONE && c.faceUp()) a = new Action.DeclareAttack(c.uid(),
                        theirs.isEmpty() || rng.nextInt(5) == 0 ? Action.DeclareAttack.DIRECT : theirs.get(rng.nextInt(theirs.size())));
                else if (main && c.zone() == ZoneType.MONSTER_ZONE && rng.nextInt(4) == 0) a = new Action.ChangePosition(c.uid());
                if (a != null && send(seat, a)) return true;
            }
            if (send(seat, new Action.NextPhase())) return true;
            return !p.activatable().isEmpty() && activate(seat, p.activatable().getFirst());
        }
    }

    static void fuzz(int duels, long firstSeed, java.util.function.Function<SplittableRandom, DuelDeck> decks) {
        PROBLEMS.clear();
        int finished = 0;
        for (long seed = firstSeed; seed < firstSeed + duels && PROBLEMS.size() < 30; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            Bot bot = new Bot(seed, decks.apply(rng), decks.apply(rng));
            try {
                int steps = 0;
                while (!bot.engine.state().isOver() && steps++ < 3000)
                    if (!bot.step()) { PROBLEMS.add("seed " + seed + " : bloqué sur " + bot.engine.pendingDecision()); break; }
            } catch (RuntimeException ex) {
                PROBLEMS.add("seed " + seed + " : " + ex + " @ " + Arrays.stream(ex.getStackTrace()).limit(12).map(Object::toString).toList());
            }
            if (bot.engine.state().isOver()) finished++;
        }
        assertTrue(PROBLEMS.isEmpty(), "problèmes :\n" + String.join("\n", PROBLEMS.stream().limit(30).toList()));
        assertTrue(finished >= duels * 0.6, "duels terminés : " + finished + "/" + duels);
    }

    /** Les cartes d'une worklist de lot. */
    static List<CardData> lot(String letter) {
        try {
            return Files.readAllLines(Path.of("src/test/resources/" + (letter.contains("/") ? letter : "bp01/lot-" + letter) + ".md")).stream()
                    .filter(l -> l.startsWith("- ")).map(l -> BY_ID.get(Long.parseLong(l.substring(2, l.indexOf(' ', 2))))).toList();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static final String[] COMMON = {"Dark Hole", "Mystical Space Typhoon", "Raigeki Break", "Monster Reborn", "Book of Moon", "Mirror Force", "Pot of Greed", "Mystic Tomato"};

    static void play(int duels, long seed, String letter, String... help) {
        List<CardData> cards = java.util.Arrays.stream(letter.split("\\+")).flatMap(l -> lot(l).stream()).toList();   // « a+b » : deux lots mêlés
        List<CardData> main = cards.stream().filter(c -> !c.isExtraDeck()).toList();
        List<CardData> extra = new ArrayList<>(cards.stream().filter(CardData::isExtraDeck).toList());
        for (String h : help) if (RealDuel.card(h).isExtraDeck()) extra.add(RealDuel.card(h));
        fuzz(duels, seed, rng -> {
            List<Long> m = new ArrayList<>(), x = new ArrayList<>();
            while (m.size() < 40) {
                int r = rng.nextInt(10);
                CardData c = r < 6 ? main.get(rng.nextInt(main.size())) : RealDuel.card(r < 8 ? help[rng.nextInt(help.length)] : COMMON[rng.nextInt(COMMON.length)]);
                if (!c.isExtraDeck()) m.add(c.id());
            }
            while (x.size() < 15) x.add(extra.get(x.size() % extra.size()).id());
            return new DuelDeck(m, x);
        });
    }

    @Test
    void lotE() { play(150, 1_100_000, "E", "Vylon Cube", "Vylon Prism", "Vylon Sphere", "Vylon Sigma", "Vylon Epsilon", "Gishki Beast", "Gishki Ariel", "Gishki Aquamirror", "Gusto Egul", "Gusto Gulldo", "Gusto Thunbolt", "Daigusto Gulldos"); }
}
