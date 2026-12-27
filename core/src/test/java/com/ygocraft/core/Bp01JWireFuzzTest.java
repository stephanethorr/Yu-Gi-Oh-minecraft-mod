package com.ygocraft.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.duel.DuelSession.Outbound;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.Message.DuelPrompt;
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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Fuzz « comme un joueur » des 90 cartes de BP01 lots A-D : chaque message passe par le codec réseau, et chaque client ne
 * décide qu'avec sa vue et son invite. Tout ce que le client propose doit être accepté, traduit (fr et en), et ne rien
 * révéler de caché.
 */
class Bp01JWireFuzzTest {
    static final long[][] LOTS = {
            {60645181, 87008374, 13492423, 50491121, 26885836, 52370835, 89774530, 25163248, 52158283, 88552992, 15941690, 51435705, 87430304, 93730230, 39139935, 66523544, 90673413, 27068117, 53466826, 90951921, 26345570, 52340274, 13166204, 49551909, 86555018, 11228035, 9161357},
            {14824019, 40213117, 87608852, 13002461, 49191560, 86585274, 92918648, 89739383, 25123082, 52628687, 88616795, 56174248, 40230018, 65301952, 54719828, 4192696, 76372778, 86778566, 28290705, 14289852, 87890143},
            {12980373, 49374988, 75363626, 11868731, 48252330, 74641045, 1045143, 47030842, 73428497, 923596, 28912357, 14001430, 12940613, 48439321, 75833426, 87347365, 95637655, 7852878, 1005587, 48216773},
            {71594310, 19163116, 45662855, 72056560, 8041569, 45439263, 11834972, 71616908, 8611007, 3989465, 39261576, 38049934, 43114901, 89609515, 8692301, 34086406, 72142276, 72029628, 69069911, 82579942, 74611888, 40383551}};

    /** Partenaires par lot (pour que les effets aient de quoi se déclencher) ; {@code @} = Extra Deck. */
    static final String[][] SUPPORT = {
            {"Gene-Warped Warwolf", "Blue-Eyes White Dragon", "Gagaga Magician", "Gagaga Girl", "@Number 39: Utopia", "@Number C39: Utopia Ray"},
            {"Frequency Magician", "Dark Magician", "Magician's Valkyria", "Hinotama", "Pot of Greed"},
            {"Geargiano", "Cyber Dragon", "Mystical Elf", "Giant Soldier of Stone"},
            {"Gem-Knight Garnet", "Gem-Knight Sapphire", "Gem-Knight Tourmaline", "Gem-Knight Fusion", "Laval Miller", "Laval Burner", "Laval Warrior", "Cyber Dragon", "Effect Veiler", "Shine Knight"}};
    static final String[] COMMON = {"Mystical Space Typhoon", "Smashing Ground", "Dark Hole", "Book of Moon", "Mirror Force",
            "Raigeki Break", "Monster Reborn", "Change of Heart", "Beaver Warrior", "Gene-Warped Warwolf", "Axe of Despair"};

    static final class Game {
        final UUID[] seats = {UUID.randomUUID(), UUID.randomUUID()};
        final DuelEngine engine;
        final DuelSession session;
        final DuelView[] view = new DuelView[2];
        final DuelPrompt[] prompt = new DuelPrompt[2];
        String rejected;
        long tick = 1;

        Game(long seed, DuelDeck a, DuelDeck b) {
            engine = new DuelEngine(RealDuel.catalog(), RealDuel.scripts(), DuelConfig.STANDARD, seed);
            session = new DuelSession("j", seats[0], seats[1], List.of("A", "B"), engine, DuelSession.Timeouts.STANDARD);
            session.setAutoPassWhenNoResponse(seed % 2 == 0);
            receive(session.start(a, b, (int) (seed % 2), 0));
        }

        void receive(List<Outbound> out) {
            for (Outbound o : out) {
                Message.S2C m = (Message.S2C) ProtocolCodec.decode(ProtocolCodec.encode(o.message()));
                int seat = o.to().equals(seats[0]) ? 0 : 1;
                switch (m) {
                    case Message.DuelSnapshot s -> view[seat] = s.view();
                    case DuelPrompt p -> prompt[seat] = p;
                    case Message.ActionRejected r -> rejected = r.errorKey();
                    default -> {}
                }
            }
        }

        boolean send(int seat, Action a) {
            rejected = null;
            receive(session.handle(seats[seat], new Message.DuelActionMsg("j", prompt[seat].seq(), a), tick++));
            if (rejected != null) { rejectedKeys.add(rejected); return false; }
            return true;
        }
    }

    static final Set<String> rejectedKeys = new TreeSet<>();
    static final Set<String> problems = new TreeSet<>();
    static final Set<String> offered = new TreeSet<>(), procedures = new TreeSet<>();
    static JsonObject[] lang;

    static String name(long id) { return RealDuel.catalog().all().stream().filter(c -> c.id() == id).findFirst().orElseThrow().name(); }

    static void translated(String key, String where) {
        for (JsonObject l : lang) if (!l.has(key)) problems.add("clé non traduite " + key + " (" + where + ")");
    }

    static DuelDeck deck(int lot, SplittableRandom rng) {
        List<Long> main = new ArrayList<>(), extra = new ArrayList<>();
        for (long id : LOTS[lot]) {
            CardData c = RealDuel.catalog().all().stream().filter(x -> x.id() == id).findFirst().orElseThrow();
            if (c.isExtraDeck()) { extra.add(id); extra.add(id); } else { main.add(id); main.add(id); }
        }
        for (String n : SUPPORT[lot])
            if (n.startsWith("@")) extra.add(RealDuel.card(n.substring(1)).id());
            else { main.add(RealDuel.card(n).id()); main.add(RealDuel.card(n).id()); }
        for (String n : COMMON) main.add(RealDuel.card(n).id());
        Collections.shuffle(main, new Random(rng.nextLong()));
        return new DuelDeck(new ArrayList<>(main.subList(0, Math.min(60, main.size()))), extra);
    }

    static <T> List<T> pick(List<T> from, int min, int max, SplittableRandom rng) {
        List<T> copy = new ArrayList<>(from);
        Collections.shuffle(copy, new Random(rng.nextLong()));
        int hi = Math.min(max, copy.size());
        int n = hi <= min ? min : min + rng.nextInt(hi - min + 1);
        return new ArrayList<>(copy.subList(0, Math.min(n, copy.size())));
    }

    static CardView seen(DuelView v, int uid) { return v.cards().stream().filter(c -> c.uid() == uid).findFirst().orElse(null); }

    static String cardName(DuelView v, int uid) {
        CardView c = seen(v, uid);
        return c == null || c.cardId() == CardView.HIDDEN ? "?" : name(c.cardId());
    }

    /** Ce que l'écran propose de cliquer : libellés, cibles. */
    static void check(Game g, int s) {
        DuelPrompt p = g.prompt[s];
        DuelView v = g.view[s];
        for (CardView c : v.cards()) {
            boolean secret = c.controller() != s && (c.zone() == ZoneType.HAND || c.zone().isOnField() && !c.faceUp());
            if (secret && c.zone() != ZoneType.HAND && c.cardId() != CardView.HIDDEN) problems.add("carte Posée adverse visible : " + name(c.cardId()));
        }
        if (p.kind() == PromptKind.SELECT) {
            if (!p.activatable().isEmpty() && !p.activatable().getFirst().effectKey().startsWith("opt:")) {
                for (ActivatableEffect e : p.activatable()) {
                    CardView c = seen(v, e.uid());
                    if (c != null && c.cardId() == CardView.HIDDEN && !e.effectKey().equals("0") && c.controller() != s)
                        problems.add("choix " + p.trigger() + " révèle une carte cachée : " + name(Long.parseLong(e.effectKey())) + " en " + c.zone());
                }
            } else for (ActivatableEffect e : p.activatable()) if (!e.effectKey().startsWith("opt:number:")) translated(e.effectKey().substring(4), p.trigger());
            translated(p.trigger(), "question");
            return;
        }
        if (p.kind() == PromptKind.DISCARD) return;
        Map<Integer, List<String>> byUid = new HashMap<>();
        for (ActivatableEffect e : p.activatable()) {
            byUid.computeIfAbsent(e.uid(), k -> new ArrayList<>()).add(e.effectKey());
            offered.add(cardName(v, e.uid()));
        }
        byUid.forEach((uid, keys) -> {
            if (keys.size() > 1) {
                Set<String> labels = new HashSet<>();
                for (String k : keys) {
                    String key = "ygocraft.ui.action.activate." + (k.startsWith("borrowed_") ? "borrowed" : k);
                    translated(key, cardName(v, uid));
                    for (JsonObject l : lang) if (l.has(key) && !labels.add(l.hashCode() + l.get(key).getAsString()))
                        problems.add("deux boutons au même libellé : " + cardName(v, uid) + " " + keys);
                }
            }
        });
    }

    /** @return false si une proposition du serveur a été refusée alors que le client ne pouvait pas le savoir. */
    static void offeredMove(Game g, int s, ActivatableEffect e, SplittableRandom rng, long seed) {
        String who = cardName(g.view[s], e.uid()) + " [" + e.effectKey() + "]";
        String error = null;
        for (int i = 0; i < 25; i++) {
            if (g.send(s, new Action.Activate(e.uid(), e.effectKey(), pick(e.targetCandidates(), e.minTargets(), e.maxTargets(), rng)))) return;
            error = g.rejected;
        }
        problems.add("seed " + seed + " : effet proposé mais refusé : " + who + " " + error + " cibles " + e.minTargets() + "-" + e.maxTargets() + "/" + e.targetCandidates().size());
        g.send(s, new Action.Pass());
    }

    static void move(Game g, int s, SplittableRandom rng, long seed) {
        DuelPrompt p = g.prompt[s];
        DuelView v = g.view[s];
        switch (p.kind()) {
            case SELECT -> {
                List<Integer> all = p.activatable().stream().map(ActivatableEffect::uid).toList();
                ActivatableEffect f = p.activatable().getFirst();
                for (int i = 0; i < 200; i++) {
                    int asked = p.seq();
                    if (g.send(s, new Action.Select(pick(all, f.minTargets(), f.maxTargets(), rng)))) return;
                    if (g.prompt[s].seq() != asked) return;          // activation annulée : nouvelle invite reçue
                }
                problems.add("seed " + seed + " : aucun choix accepté pour " + p.trigger() + " " + g.rejected);
                g.send(s, new Action.Surrender());
            }
            case DISCARD -> {
                ActivatableEffect f = p.activatable().getFirst();
                g.send(s, new Action.Discard(pick(p.activatable().stream().map(ActivatableEffect::uid).toList(), f.minTargets(), f.minTargets(), rng)));
            }
            case TRIGGER -> {
                if (p.optional() && rng.nextInt(5) == 0) g.send(s, new Action.Pass());
                else offeredMove(g, s, p.activatable().getFirst(), rng, seed);
            }
            case RESPOND -> {
                if (!p.activatable().isEmpty() && rng.nextInt(3) == 0)
                    offeredMove(g, s, p.activatable().get(rng.nextInt(p.activatable().size())), rng, seed);
                else g.send(s, new Action.Pass());
            }
            case OPEN -> {
                if (!p.activatable().isEmpty() && rng.nextInt(3) > 0) { offeredMove(g, s, p.activatable().get(rng.nextInt(p.activatable().size())), rng, seed); return; }
                List<CardView> mine = v.cards().stream().filter(c -> c.controller() == s && c.zone() == ZoneType.MONSTER_ZONE).toList();
                List<Integer> field = mine.stream().map(CardView::uid).toList();
                List<Action> moves = new ArrayList<>();
                for (CardView c : v.cards()) {
                    if (c.controller() != s) continue;
                    CardData data = c.cardId() == CardView.HIDDEN ? null
                            : RealDuel.catalog().all().stream().filter(x -> x.id() == c.cardId()).findFirst().orElse(null);
                    if (data == null) continue;
                    var marker = v.markersOf(c.uid()).stream().filter(m -> m.key().equals(DuelView.Marker.PROCEDURE)).findFirst();
                    if (marker.isPresent() && v.phase().startsWith("MAIN") && rng.nextInt(2) == 0) {
                        procedures.add(data.name());
                        int kind = marker.get().value();
                        List<Integer> mats = v.cards().stream().filter(m -> m.zone() == ZoneType.MONSTER_ZONE
                                && (kind == DuelView.Marker.PICK_BOTH || kind == DuelView.Marker.PICK_OWN && m.controller() == s
                                || kind == DuelView.Marker.PICK_THEIRS && m.controller() != s)).map(CardView::uid).toList();
                        for (int i = 0; i < 30; i++)
                            if (g.send(s, new Action.ProcedureSummon(c.uid(), mats.isEmpty() ? List.of() : pick(mats, 0, 5, rng), Action.ANY_ZONE))) return;
                    }
                    if (c.zone() == ZoneType.HAND) {
                        if (data.isMonster()) {
                            int lvl = data.monster().level(), need = lvl >= 7 ? 2 : lvl >= 5 ? 1 : 0;
                            List<Integer> t = pick(field, need, need, rng);
                            moves.add(new Action.NormalSummon(c.uid(), t));
                            moves.add(new Action.NormalSummon(c.uid(), t));
                            moves.add(new Action.SetMonster(c.uid(), t));
                        } else moves.add(new Action.SetSpellTrap(c.uid()));
                    } else if (c.zone() == ZoneType.EXTRA_DECK) {
                        if (field.size() >= 2) {
                            moves.add(new Action.ProcedureSummon(c.uid(), pick(field, 2, 3, rng), Action.ANY_ZONE));
                            // Xyz : comme un joueur, des monstres de même Niveau (lu dans la vue)
                            mine.stream().collect(java.util.stream.Collectors.groupingBy(CardView::level)).values().stream()
                                    .filter(same -> same.size() >= 2).forEach(same -> {
                                        for (int k = 0; k < 3; k++) moves.add(new Action.ProcedureSummon(c.uid(),
                                                pick(same.stream().map(CardView::uid).toList(), 2, 3, rng), Action.ANY_ZONE));
                                    });
                        }
                    } else if (c.zone() == ZoneType.MONSTER_ZONE) {
                        if (c.position() == BattlePosition.FACE_DOWN_DEFENSE) moves.add(new Action.FlipSummon(c.uid()));
                        else moves.add(new Action.ChangePosition(c.uid()));
                        if (data.isMonster() && data.name().startsWith("Gem-Knight") && c.faceUp()) moves.add(new Action.NormalSummon(c.uid(), List.of()));
                        if (v.phase().startsWith("BATTLE")) {
                            moves.add(new Action.DeclareAttack(c.uid(), Action.DeclareAttack.DIRECT));
                            for (CardView t : v.cards())
                                if (t.controller() != s && t.zone() == ZoneType.MONSTER_ZONE) {
                                    moves.add(new Action.DeclareAttack(c.uid(), t.uid()));
                                    moves.add(new Action.DeclareAttack(c.uid(), t.uid()));
                                }
                        }
                    }
                }
                Collections.shuffle(moves, new Random(rng.nextLong()));
                for (Action a : moves.subList(0, Math.min(6, moves.size()))) if (g.send(s, a)) return;
                g.send(s, new Action.NextPhase());
            }
            default -> {}
        }
    }

    @Test
    void playersDecidingFromViewAndPromptNeverGetStuckOrSeeHiddenCards() throws IOException {
        play(1, Integer.getInteger("ygocraft.bp01j", 600) / 2);
    }

    /** Une moitié des graines par classe ({@code Bp01JWireFuzz2Test}) : 6 min sur un seul cœur de la CI. */
    static void play(int first, int last) throws IOException {
        problems.clear(); offered.clear(); procedures.clear(); rejectedKeys.clear();
        lang = new JsonObject[2];
        int i = 0;
        for (String l : List.of("en_us", "fr_fr"))
            lang[i++] = JsonParser.parseString(Files.readString(Path.of("../mod/src/main/resources/assets/ygocraft/lang/" + l + ".json"))).getAsJsonObject();
        for (long seed = first; seed <= last && problems.size() < 40; seed++) {
            SplittableRandom rng = new SplittableRandom(seed * 7919);
            int lot = (int) (seed % 4);
            int step = 0;
            try {
                Game g = new Game(seed, deck(lot, rng), deck(seed % 5 == 0 ? rng.nextInt(4) : lot, rng));
                for (; step < 1500; step++) {
                    int s = g.prompt[0].kind() != PromptKind.WAIT ? 0 : 1;
                    if (g.prompt[s].kind() == PromptKind.OVER || g.prompt[s].kind() == PromptKind.WAIT) break;
                    check(g, s);
                    move(g, s, rng, seed);
                }
            } catch (RuntimeException ex) {
                problems.add("seed " + seed + " pas " + step + " : " + ex + " @ " + Arrays.stream(ex.getStackTrace()).limit(12).toList());
            }
        }
        for (String k : rejectedKeys) translated(k, "refus");
        List<String> never = new ArrayList<>();
        for (long[] lot : LOTS) for (long id : lot) if (!offered.contains(name(id)) && !procedures.contains(name(id))) never.add(name(id));
        System.out.println("jamais proposées : " + never);
        assertTrue(problems.isEmpty(), "problèmes :\n" + String.join("\n", problems));
    }
}
