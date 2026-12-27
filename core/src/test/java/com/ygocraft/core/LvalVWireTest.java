package com.ygocraft.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.WireDuelTest.Wire;
import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LVAL → PGLD côté joueur, par le protocole : chaque effet activé depuis la main ou le Cimetière est proposé seulement quand il faut,
 * avec ses cibles surlignées et ses libellés fr/en. Une carte du Cimetière proposée dans une invite OPEN/RESPOND, visible et à soi,
 * donne les DEUX chemins de l'écran (bouton sur la carte cliquée et bouton en bas à gauche : DuelScreen les tire de la même liste).
 */
class LvalVWireTest {
    /** La carte jouée et de quoi rendre l'effet possible ; {@code enable} rend les cibles attendues (vide = rien à vérifier). */
    record Play(CardInstance card, Supplier<List<CardInstance>> enable) {}

    static Play play(CardInstance card, Runnable enable) { return new Play(card, () -> { enable.run(); return List.of(); }); }

    static Play aim(CardInstance card, Supplier<List<CardInstance>> enable) { return new Play(card, enable); }

    static CardInstance mon(Wire w, String name, int p) { return w.setup.monster(name, p); }

    static boolean procedureButton(Wire w, CardInstance c) {
        var marks = w.view[0].markersOf(c.uid);
        return marks.stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE))
                && marks.stream().noneMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE_BLOCKED));
    }

    static Wire wire() {
        Wire w = new Wire(false);
        w.advanceTo(3, "MAIN1");
        return w;
    }

    static CardInstance xyz(Wire w, String name, int units) { return Bp01JWireTest.xyz(w, name, 0, units); }

    static CardInstance fieldSpell(Wire w, String name, int p) {
        CardInstance c = w.setup.hand(name, p);
        w.engine.state().moveCard(c, ZoneType.FIELD_ZONE, p, 0);
        c.setFaceUp(true);
        c.setTurnPlaced(0);
        return c;
    }

    static void lang(Wire w, int uid) {
        List<ActivatableEffect> mine = w.prompt[0].activatable().stream().filter(a -> a.uid() == uid).toList();
        if (mine.size() < 2) return;                          // un seul effet : bouton « Activer »
        for (String l : List.of("en_us", "fr_fr")) {
            JsonObject strings;
            try {
                strings = JsonParser.parseString(Files.readString(Path.of("../mod/src/main/resources/assets/ygocraft/lang/" + l + ".json")))
                        .getAsJsonObject();
            } catch (IOException e) {
                throw new AssertionError(e);
            }
            for (ActivatableEffect a : mine) assertTrue(strings.has("ygocraft.ui.action.activate." + a.effectKey()), l + " " + a.effectKey());
        }
    }

    static void visibleToMe(Wire w, CardInstance c) {
        ZoneType zone = w.engine.state().card(c.uid).zone();
        assertFalse(w.seen(0, c.uid).hidden(), "ma carte est visible");
        assertEquals(0, w.seen(0, c.uid).controller());
        assertEquals(zone, w.seen(0, c.uid).zone());
        if (zone == ZoneType.HAND) assertTrue(w.seen(1, c.uid).hidden(), "main cachée à l'adversaire");
        assertFalse(w.isOffered(1, c.uid), "rien pour l'adversaire");
    }

    /** Proposé seulement après {@code enable}, cibles exactes, puis activé et résolu jusqu'à une invite OPEN. */
    static void button(Function<Wire, Play> setup, boolean negative) {
        Wire w = wire();
        Play p = setup.apply(w);
        w.refresh();
        if (negative) assertFalse(w.isOffered(0, p.card.uid), "proposé trop tôt : " + w.prompt[0]);
        var targets = p.enable.get();
        w.refresh();
        assertEquals(PromptKind.OPEN, w.prompt[0].kind());
        ActivatableEffect e = w.offered(0, p.card.uid);
        lang(w, p.card.uid);
        visibleToMe(w, p.card);
        if (!targets.isEmpty()) assertEquals(targets.stream().map(c -> c.uid).sorted().toList(),
                e.targetCandidates().stream().sorted().toList(), "cibles surlignées");
        int need = e.minTargets();
        ZoneType from = w.engine.state().card(p.card.uid).zone();
        w.send(0, new Action.Activate(p.card.uid, e.effectKey(), e.targetCandidates().subList(0, need)));
        w.settle();
        assertFalse(from == ZoneType.GRAVEYARD && w.isOffered(0, p.card.uid)
                && w.engine.state().card(p.card.uid).zone() != ZoneType.GRAVEYARD);
    }

    static DynamicTest t(String name, Function<Wire, Play> setup) { return DynamicTest.dynamicTest(name, () -> button(setup, true)); }

    static DynamicTest always(String name, Function<Wire, Play> setup) { return DynamicTest.dynamicTest(name, () -> button(setup, false)); }

    @TestFactory
    Stream<DynamicTest> fromTheHand() {
        return Stream.of(
                t("Bujingi Peacock (MP2)", w -> {
                    var c = w.setup.hand("Bujingi Peacock", 0);
                    w.setup.deck("Bujin Yamato", 0);
                    return play(c, () -> w.advanceTo(3, "MAIN2"));
                }),
                t("Bujingi Swallow", w -> aim(w.setup.hand("Bujingi Swallow", 0), () -> List.of(mon(w, "Bujin Yamato", 0)))),
                t("Silent Wobby (zone adverse libre)", w -> {
                    var c = w.setup.hand("Silent Wobby", 0);
                    List<CardInstance> five = new ArrayList<>();
                    for (int i = 0; i < 5; i++) five.add(w.setup.monster("Beaver Warrior", 1));
                    return play(c, () -> w.engine.state().moveCard(five.getFirst(), ZoneType.GRAVEYARD, 1, -1));
                }),
                t("Gorgonic Ghoul", w -> play(w.setup.hand("Gorgonic Ghoul", 0), () -> w.setup.monster("Gorgonic Ghoul", 0))),
                t("ZW - Asura Strike", w -> aim(w.setup.hand("ZW - Asura Strike", 0), () -> List.of(xyz(w, "Number 39: Utopia", 0)))),
                t("Gwenhwyfar (main)", w -> aim(w.setup.hand("Gwenhwyfar, Queen of Noble Arms", 0), () -> List.of(mon(w, "Noble Knight Medraut", 0)))),
                t("Obedience Schooled", w -> play(w.setup.hand("Obedience Schooled", 0), () -> {
                    for (String n : List.of("Nimble Momonga", "Key Mouse", "Blade Rabbit")) w.setup.deck(n, 0);
                })),
                t("Bujinunity", w -> play(w.setup.hand("Bujinunity", 0), () -> w.setup.grave("Bujin Yamato", 0))),
                t("Bujintervention", w -> aim(w.setup.hand("Bujintervention", 0), () -> List.of(mon(w, "Bujin Yamato", 0)))),
                always("Shared Ride", w -> play(w.setup.hand("Shared Ride", 0), () -> {})),
                t("Cyber Repair Plant", w -> play(w.setup.hand("Cyber Repair Plant", 0), () -> {
                    w.setup.grave("Cyber Dragon", 0);
                    w.setup.deck("Cyber Dragon", 0);
                })),
                t("Onomatopaira", w -> play(w.setup.hand("Onomatopaira", 0), () -> w.setup.deck("Gagaga Girl", 0))),
                t("Junk Puppet", w -> aim(w.setup.hand("Junk Puppet", 0), () -> List.of(w.setup.grave("Gimmick Puppet Humpty Dumpty", 0)))),
                t("Utopia Buster", w -> play(w.setup.hand("Utopia Buster", 0), () -> {
                    xyz(w, "Number 39: Utopia", 0);
                    w.setup.monster("Beaver Warrior", 1);
                })),
                t("Rank-Down-Magic Numeron Fall", w -> aim(w.setup.hand("Rank-Down-Magic Numeron Fall", 0), () -> {
                    TdgsKit.extra(w.setup, "Number 39: Utopia", 0);
                    return List.of(xyz(w, "Number C39: Utopia Ray V", 1));
                })),
                t("Gagaga Academy Emergency Network", w -> play(w.setup.hand("Gagaga Academy Emergency Network", 0), () -> {
                    w.setup.monster("Beaver Warrior", 1);
                    w.setup.deck("Gagaga Girl", 0);
                })),
                t("Rank-Up-Magic Argent Chaos Force", w -> aim(w.setup.hand("Rank-Up-Magic Argent Chaos Force", 0), () -> {
                    TdgsKit.extra(w.setup, "Number C9: Chaos Dyson Sphere", 0);
                    return List.of(xyz(w, "Number 9: Dyson Sphere", 1));
                })),
                t("Rank-Up-Magic Astral Force", w -> aim(w.setup.hand("Rank-Up-Magic Astral Force", 0), () -> {
                    TdgsKit.extra(w.setup, "Hieratic Dragon King of Atum", 0);
                    return List.of(xyz(w, "Number 91: Thunder Spark Dragon", 1));
                })),
                t("Xyz Shift", w -> {
                    var c = w.setup.hand("Xyz Shift", 0);
                    TdgsKit.extra(w.setup, "Heroic Champion - Excalibur", 0);
                    return play(c, () -> xyz(w, "Number 39: Utopia", 1));
                }),
                t("Luminous Dragon Ritual", w -> play(w.setup.hand("Luminous Dragon Ritual", 0), () -> {
                    w.setup.hand("Paladin of Photon Dragon", 0);
                    w.setup.monster("7 Colored Fish", 0);
                })),
                t("Stand-Off", w -> aim(w.setup.hand("Stand-Off", 0), () -> List.of(mon(w, "Sangan", 0), mon(w, "Man-Eater Bug", 1)))),
                t("Hidden Temples of Necrovalley", w -> play(w.setup.hand("Hidden Temples of Necrovalley", 0), () -> {
                    fieldSpell(w, "Necrovalley", 0);
                    w.setup.monster("Gravekeeper's Spy", 0);
                })),
                always("Ghostrick Museum", w -> play(w.setup.hand("Ghostrick Museum", 0), () -> {})),
                always("Mount Sylvania", w -> play(w.setup.hand("Mount Sylvania", 0), () -> {})),
                always("Xyz Override", w -> play(w.setup.hand("Xyz Override", 0), () -> {})),
                always("Chronomaly City Babylon", w -> play(w.setup.hand("Chronomaly City Babylon", 0), () -> {})));
    }

    @TestFactory
    Stream<DynamicTest> fromTheGraveyard() {
        return Stream.of(
                t("Bujingi Fox", w -> play(w.setup.grave("Bujingi Fox", 0), () -> w.setup.hand("Bujin Yamato", 0))),
                t("Bujingi Hare", w -> aim(w.setup.grave("Bujingi Hare", 0), () -> List.of(mon(w, "Bujin Yamato", 0)))),
                t("Skill Prisoner", w -> aim(w.setup.grave("Skill Prisoner", 0), () -> List.of(mon(w, "Beaver Warrior", 0)))),
                t("Overlay Booster", w -> play(w.setup.grave("Overlay Booster", 0), () -> xyz(w, "Gem-Knight Pearl", 1))),
                t("Overlay Sentinel", w -> aim(w.setup.grave("Overlay Sentinel", 0), () -> {
                    var foe = mon(w, "Beaver Warrior", 1);
                    xyz(w, "Gem-Knight Pearl", 1);
                    return List.of(foe);
                })),
                t("Cyber Dragon Core", w -> play(w.setup.grave("Cyber Dragon Core", 0), () -> {
                    w.setup.monster("Beaver Warrior", 1);
                    w.setup.deck("Cyber Dragon", 0);
                })),
                t("Gorgonic Golem", w -> aim(w.setup.grave("Gorgonic Golem", 0), () -> List.of(w.setup.setCard("Mirror Force", 1)))),
                t("Gimmick Puppet Dreary Doll", w -> play(w.setup.grave("Gimmick Puppet Dreary Doll", 0),
                        () -> w.setup.grave("Gimmick Puppet Humpty Dumpty", 0))),
                t("Gwenhwyfar (Cimetière)", w -> aim(w.setup.grave("Gwenhwyfar, Queen of Noble Arms", 0), () -> List.of(mon(w, "Noble Knight Medraut", 0)))),
                t("Luminous Dragon Ritual (Cimetière)", w -> play(w.setup.grave("Luminous Dragon Ritual", 0), () -> {
                    w.setup.hand("Paladin of Photon Dragon", 0);
                    w.setup.grave("7 Colored Fish", 0);
                })));
    }

    @TestFactory
    Stream<DynamicTest> procedureMarkers() {
        record Proc(String name, java.util.function.Consumer<Wire> enable) {}
        return Stream.of(
                new Proc("Chronomaly Moai Carrier", w -> w.setup.monster("Beaver Warrior", 1)),
                new Proc("Chronomaly Tula Guardian", w -> fieldSpell(w, "Mount Sylvania", 1)),
                new Proc("Gimmick Puppet Magnet Doll", w -> {
                    w.setup.monster("Gimmick Puppet Humpty Dumpty", 0);
                    w.setup.monster("Beaver Warrior", 1);
                }),
                new Proc("Dododo Buster", w -> w.setup.monster("Beaver Warrior", 1)),
                new Proc("Gillagillancer", w -> w.setup.monster("Beaver Warrior", 1)),
                new Proc("Deep-Space Cruiser IX", w -> w.setup.hand("Cyber Dragon", 0)),
                new Proc("Sirenorca", w -> {
                    w.setup.monster("7 Colored Fish", 0);
                    w.setup.monster("Harpie Lady", 0);
                }),
                new Proc("Overlay Booster", w -> w.setup.monster("Blue-Eyes White Dragon", 0))
        ).map(p -> DynamicTest.dynamicTest(p.name, () -> {
            Wire w = wire();
            CardInstance c = w.setup.hand(p.name, 0);
            w.refresh();
            assertFalse(procedureButton(w, c), "trop tôt");
            p.enable.accept(w);
            w.refresh();
            assertTrue(procedureButton(w, c), "bouton « Invocation Spéciale »");
            assertTrue(w.view[1].markersOf(c.uid).stream().noneMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE)));
        }));
    }

    /** Un effet « Quand … » depuis la main ou le Cimetière : {@code event} est joué par le réseau, l'invite TRIGGER propose la carte. */
    record Trig(CardInstance card, Runnable event) {}

    static DynamicTest trig(String name, Function<Wire, Trig> setup) {
        return DynamicTest.dynamicTest(name, () -> {
            Wire w = wire();
            Trig t = setup.apply(w);
            w.refresh();
            assertNotEquals(PromptKind.TRIGGER, w.prompt[0].kind(), "proposé avant l'événement");
            t.event.run();
            for (int i = 0; i < 30 && !(w.prompt[0].kind() == PromptKind.TRIGGER && w.isOffered(0, t.card.uid)); i++) {
                int s = w.acting();
                var pr = w.prompt[s];
                if (pr.kind() == PromptKind.RESPOND || pr.kind() == PromptKind.TRIGGER && pr.optional()) w.send(s, new Action.Pass());
                else if (pr.kind() == PromptKind.SELECT) w.send(s, new Action.Select(List.of(pr.activatable().getFirst().uid())));
                else break;
            }
            assertEquals(PromptKind.TRIGGER, w.prompt[0].kind(), "invite de l'effet : " + w.prompt[0] + " / " + w.prompt[1]
                    + " ; carte en " + w.engine.state().card(t.card.uid).zone());
            assertTrue(w.prompt[0].optional(), "« vous pouvez » : on peut refuser");
            ActivatableEffect e = w.offered(0, t.card.uid);
            assertFalse(w.seen(0, t.card.uid).hidden());
            assertFalse(w.isOffered(1, t.card.uid));
            w.send(0, new Action.Activate(t.card.uid, e.effectKey(), e.targetCandidates().subList(0, e.minTargets())));
            w.settle();
        });
    }

    /** Le joueur adverse attaque (tour 4) ; {@code target} = null pour une attaque directe. */
    static Runnable foeAttacks(Wire w, CardInstance attacker, CardInstance target) {
        return () -> {
            w.advanceTo(4, "BATTLE");
            w.send(1, new Action.DeclareAttack(attacker.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid));
        };
    }

    static Runnable iCast(Wire w, CardInstance spell) { return () -> { w.refresh(); w.activate(0, spell); }; }

    /** Fin du tour adverse jusqu'à l'invite de la carte (Draw ou Standby Phase du tour 5). */
    static void nextOfMyTurns(Wire w, CardInstance c) {
        for (int i = 0; i < 8 && !(w.prompt[0].kind() == PromptKind.TRIGGER && w.isOffered(0, c.uid)); i++)
        {
                int s = w.acting();
                var pr = w.prompt[s];
                w.send(s, switch (pr.kind()) {
                    case OPEN -> new Action.NextPhase();
                    case DISCARD -> new Action.Discard(pr.activatable().subList(0, pr.activatable().getFirst().minTargets())
                            .stream().map(ActivatableEffect::uid).toList());
                    default -> new Action.Pass();
                });
            }
    }

    @TestFactory
    Stream<DynamicTest> triggersFromHandAndGraveyard() {
        return Stream.of(
                trig("Ghostrick Jackfrost (main, attaque directe)", w ->
                        new Trig(w.setup.hand("Ghostrick Jackfrost", 0), foeAttacks(w, mon(w, "Beaver Warrior", 1), null))),
                trig("Ghostrick Mary (main, dommages)", w -> {
                    w.setup.deck("Ghostrick Stein", 0);
                    return new Trig(w.setup.hand("Ghostrick Mary", 0), foeAttacks(w, mon(w, "Beaver Warrior", 1), null));
                }),
                trig("Rainbow Kuriboh (main)", w ->
                        new Trig(w.setup.hand("Rainbow Kuriboh", 0), foeAttacks(w, mon(w, "Beaver Warrior", 1), null))),
                trig("Rainbow Kuriboh (Cimetière)", w ->
                        new Trig(w.setup.grave("Rainbow Kuriboh", 0), foeAttacks(w, mon(w, "Beaver Warrior", 1), null))),
                trig("Gimmick Puppet Shadow Feeler (Cimetière)", w ->
                        new Trig(w.setup.grave("Gimmick Puppet Shadow Feeler", 0), foeAttacks(w, mon(w, "Beaver Warrior", 1), null))),
                trig("Bujingi Pavo (main)", w -> {
                    w.setup.deck("Bujin Mikazuchi", 0);
                    return new Trig(w.setup.hand("Bujingi Pavo", 0),
                            foeAttacks(w, mon(w, "Blue-Eyes White Dragon", 1), mon(w, "Bujin Yamato", 0)));
                }),
                trig("Thorny Beast (Cimetière)", w -> new Trig(w.setup.grave("Interplanetarypurplythorny Beast", 0),
                        foeAttacks(w, mon(w, "Blue-Eyes White Dragon", 1), mon(w, "Gene-Warped Warwolf", 0)))),
                trig("Bujin Arasuda (main, Bujin banni)", w -> {
                    var hare = w.setup.grave("Bujingi Hare", 0);
                    var y = mon(w, "Bujin Yamato", 0);
                    return new Trig(w.setup.hand("Bujin Arasuda", 0), () -> {
                        w.refresh();
                        w.activate(0, hare, y);
                    });
                }),
                trig("Gorgonic Gargoyle (main, Roche Invoquée)", w -> {
                    var rock = w.setup.hand("Giant Soldier of Stone", 0);
                    return new Trig(w.setup.hand("Gorgonic Gargoyle", 0), () -> {
                        w.refresh();
                        w.send(0, new Action.NormalSummon(rock.uid, List.of()));
                    });
                }),
                trig("Silent Honor DARK (Cimetière, détruite)", w -> {
                    var dark = xyz(w, "Number C101: Silent Honor DARK", 1);
                    w.setup.grave("Number 101: Silent Honor ARK", 0);
                    return new Trig(dark, iCast(w, w.setup.hand("Dark Hole", 0)));
                }),
                trig("Sylvan Peaskeeper (Cimetière, excavé)", w -> {
                    var peas = w.engine.state().moveCard(w.setup.deck("Sylvan Peaskeeper", 0), ZoneType.DECK, 0, 0);
                    w.setup.grave("Sylvan Flowerknight", 0);
                    var h = mon(w, "Sylvan Hermitree", 0);
                    return new Trig(peas, () -> {
                        w.refresh();
                        w.activate(0, h);
                    });
                }),
                trig("Chirubimé (Cimetière, détruite par l'adversaire)", w -> {
                    var chi = mon(w, "Chirubimé, Princess of Autumn Leaves", 0);
                    w.setup.deck("Sylvan Peaskeeper", 0);
                    var foe = mon(w, "Blue-Eyes White Dragon", 1);
                    return new Trig(chi, foeAttacks(w, foe, chi));
                }),
                trig("Cyber Dragon Nova (Cimetière)", w -> {
                    var nova = xyz(w, "Cyber Dragon Nova", 0);
                    TdgsKit.extra(w.setup, "Cyber Twin Dragon", 0);
                    var hole = w.setup.hand("Raigeki", 1);
                    return new Trig(nova, () -> {                      // par un EFFET adverse seulement
                        w.advanceTo(4, "MAIN1");
                        w.activate(1, hole);
                    });
                }),
                trig("Duston Roller (Cimetière)", w -> {
                    var roller = w.setup.setCard("Duston Roller", 0);
                    w.setup.deck("House Duston", 0);
                    var mst = w.setup.hand("Mystical Space Typhoon", 1);
                    return new Trig(roller, () -> {
                        w.advanceTo(4, "MAIN1");
                        w.activate(1, mst, roller);
                    });
                }),
                trig("Ghostrick Dullahan (Cimetière)", w -> {
                    var head = xyz(w, "Ghostrick Dullahan", 0);
                    w.setup.grave("Ghostrick Yeti", 0);
                    return new Trig(head, iCast(w, w.setup.hand("Dark Hole", 0)));
                }),
                trig("Tackle Crusader (Cimetière)", w -> {
                    var t2 = mon(w, "Tackle Crusader", 0);
                    fieldSpell(w, "Mount Sylvania", 1);
                    return new Trig(t2, iCast(w, w.setup.hand("Dark Hole", 0)));
                }),
                trig("Argent Chaos Force (Cimetière)", w -> {
                    var back = w.setup.grave("Rank-Up-Magic Argent Chaos Force", 0);
                    TdgsKit.extra(w.setup, "Number C9: Chaos Dyson Sphere", 0);
                    var base = xyz(w, "Number 9: Dyson Sphere", 1);
                    var spell = w.setup.hand("Rank-Up-Magic Argent Chaos Force", 0);
                    return new Trig(back, () -> {
                        w.refresh();
                        w.activate(0, spell, base);
                    });
                }),
                trig("Astral Force (Cimetière, à la pioche)", w -> {
                    var back = w.setup.grave("Rank-Up-Magic Astral Force", 0);
                    return new Trig(back, () -> {
                        w.advanceTo(4, "MAIN1");
                        nextOfMyTurns(w, back);
                    });
                }),
                trig("Majiosheldon (Cimetière, Standby)", w -> {
                    var maj = mon(w, "Majiosheldon", 0);
                    var skull = w.setup.hand("Summoned Skull", 0);
                    return new Trig(maj, () -> {
                        w.refresh();
                        w.send(0, new Action.NormalSummon(skull.uid, List.of(maj.uid)));
                        w.settle();
                        w.advanceTo(4, "MAIN1");
                        nextOfMyTurns(w, maj);
                    });
                }),
                trig("Cyber Dragon Drei (bannie)", w -> {
                    var drei = mon(w, "Cyber Dragon Drei", 0);
                    mon(w, "Cyber Dragon", 0);
                    var nova = xyz(w, "Cyber Dragon Nova", 0);
                    return new Trig(drei, () -> {
                        w.refresh();
                        w.send(0, new Action.Activate(nova.uid, "boost", List.of()));
                        w.send(0, new Action.Select(List.of(drei.uid)));
                    });
                }),
                trig("Bujintei Tsukuyomi (Cimetière)", w -> {
                    var tsuku = xyz(w, "Bujintei Tsukuyomi", 1);
                    w.setup.grave("Bujin Yamato", 0);
                    var hole = w.setup.hand("Raigeki", 1);
                    return new Trig(tsuku, () -> {
                        w.advanceTo(4, "MAIN1");
                        w.activate(1, hole);
                    });
                }));
    }
}
