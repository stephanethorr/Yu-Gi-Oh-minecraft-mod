package com.ygocraft.core;

import com.ygocraft.core.LvalVWireTest.Play;
import com.ygocraft.core.WireDuelTest.Wire;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.core.LvalVWireTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** NECH joué par le protocole : effet proposé seulement quand il faut, cibles surlignées, bouton, main, Terrain et Cimetière. */
class NechVWireTest {

    /** Carte Pendule placée dans une Zone Pendule du joueur. */
    static CardInstance scale(Wire w, String name, int slot) {   // zone Pendule gauche, ou Zone Magie
        CardInstance c = w.setup.hand(name, 0);
        w.engine.state().moveCard(c, ZoneType.SPELL_TRAP_ZONE, 0, slot);
        c.setFaceUp(true);
        c.setTurnPlaced(0);
        return c;
    }

    static CardInstance extra(Wire w, String name) { return w.engine.state().createCard(RealDuel.card(name), 0, ZoneType.EXTRA_DECK); }

    /** Invoqué correctement avant d'aller au Cimetière. */
    static CardInstance proper(CardInstance c) { c.markProperlySummoned(); return c; }

    @TestFactory
    Stream<DynamicTest> fromTheHand() {
        return Stream.of(
                t("1st Movement Solo", w -> play(w.setup.hand("1st Movement Solo", 0), () -> w.setup.deck("Canon the Melodious Diva", 0))),
                t("Fluffal Bear", w -> play(w.setup.hand("Fluffal Bear", 0), () -> w.setup.deck("Toy Vendor", 0))),
                t("Superheavy Soulshield Wall", w -> aim(w.setup.hand("Superheavy Samurai Soulshield Wall", 0),
                        () -> List.of(mon(w, "Superheavy Samurai Swordsman", 0)))),
                t("Superheavy Soulbreaker Armor", w -> aim(w.setup.hand("Superheavy Samurai Soulbreaker Armor", 0),
                        () -> List.of(mon(w, "Superheavy Samurai Swordsman", 0)))),
                t("Superheavy Soulbang Cannon", w -> aim(w.setup.hand("Superheavy Samurai Soulbang Cannon", 0),
                        () -> List.of(mon(w, "Superheavy Samurai Swordsman", 0)))),
                t("SZW - Fenrir Sword", w -> aim(w.setup.hand("SZW - Fenrir Sword", 0), () -> List.of(xyz(w, "Number 39: Utopia", 0)))),
                t("Stardust Flash", w -> aim(w.setup.setCard("Stardust Flash", 0), () -> List.of(proper(w.setup.grave("Stardust Dragon", 0))))),
                t("Last Chapter of the Noble Knights", w -> play(w.setup.hand("Last Chapter of the Noble Knights", 0), () -> {
                    w.setup.monster("Beaver Warrior", 1);
                    w.setup.grave("Noble Arms - Gallatin", 0);
                    w.setup.grave("Noble Knight Medraut", 0);
                })),
                t("El Shaddoll Fusion", w -> play(w.setup.hand("El Shaddoll Fusion", 0), () -> {
                    extra(w, "El Shaddoll Grysta");
                    w.setup.hand("Shaddoll Beast", 0);
                    w.setup.monster("Little Chimera", 0);
                })),
                t("Fusion Reserve", w -> play(w.setup.setCard("Fusion Reserve", 0), () -> {
                    extra(w, "Frightfur Bear");
                    w.setup.deck("Edge Imp Sabres", 0);
                })),
                t("Draw Muscle", w -> aim(w.setup.hand("Draw Muscle", 0), () -> {
                    var c = mon(w, "Kuriboh", 0);
                    w.engine.state().card(c.uid).setPosition(com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE);
                    return List.of(c);
                })),
                t("Qlimate Change", w -> play(w.setup.setCard("Qlimate Change", 0), () -> {
                    var c = extra(w, "Qliphort Scout");
                    c.setFaceUp(true);
                })),
                t("Magical Star Illusion", w -> play(w.setup.hand("Magical Star Illusion", 0), () -> {
                    w.setup.monster("Beaver Warrior", 1);
                })));
    }

    @TestFactory
    Stream<DynamicTest> fromTheGraveyard() {
        return Stream.of(
                always("Edge Imp Sabres", w -> play(w.setup.grave("Edge Imp Sabres", 0), () -> w.setup.hand("Beaver Warrior", 0))),
                t("Superheavy Soulbreaker Armor", w -> aim(w.setup.grave("Superheavy Samurai Soulbreaker Armor", 0), () -> {
                    var c = mon(w, "Superheavy Samurai Swordsman", 0);
                    w.engine.state().card(c.uid).addStatModifier(0, -500);
                    return List.of(c);
                })),
                t("Fusion Substitute", w -> aim(w.setup.grave("Fusion Substitute", 0), () -> List.of(w.setup.grave("Frightfur Bear", 0)))),
                t("Strike of the Monarchs", w -> play(w.setup.grave("Strike of the Monarchs", 0), () -> w.setup.monster("Beaver Warrior", 1))),
                always("Merlin (Xyz)", w -> play(w.setup.grave("Merlin", 0), () -> {
                    extra(w, "Artorigus, King of the Noble Knights");
                    w.setup.monster("Noble Knight Medraut", 0);
                    w.setup.monster("Noble Knight Medraut", 0);
                })));
    }

    @TestFactory
    Stream<DynamicTest> fromTheField() {
        return Stream.of(
                t("Cheermole", w -> {
                    var c = mon(w, "Performapal Cheermole", 0);
                    return aim(c, () -> {
                        var b = mon(w, "Beaver Warrior", 1);
                        w.engine.state().card(b.uid).addStatModifier(300, 0);
                        return List.of(b);
                    });
                }),
                always("Canon (position)", w -> {
                    var c = mon(w, "Canon the Melodious Diva", 0);
                    return present(c);
                }),
                t("Shopina", w -> aim(mon(w, "Shopina the Melodious Maestra", 0), () -> List.of(w.setup.grave("Canon the Melodious Diva", 0)))),
                t("Rescue Hamster (zone Pendule)", w -> play(scale(w, "Rescue Hamster", PlayerState.PENDULUM_LEFT), () -> {
                    for (int i = 0; i < 2; i++) extra(w, "Performapal Cheermole").setFaceUp(true);
                })),
                t("Qliphort Scout (zone Pendule)", w -> play(scale(w, "Qliphort Scout", PlayerState.PENDULUM_LEFT), () -> w.setup.deck("Qliphort Carrier", 0))),
                t("Celestia", w -> play(fieldSpell(w, "Celestia", 0), () -> {
                    for (int i = 0; i < 3; i++) w.setup.grave("Unmasked Dragon", 0);
                })),
                t("Ebon Illusion Magician", w -> play(xyz(w, "Ebon Illusion Magician", 1), () -> w.setup.deck("Dark Magician", 0))),
                t("Dark Rebellion", w -> aim(xyz(w, "Dark Rebellion Xyz Dragon", 2), () -> List.of(mon(w, "Beaver Warrior", 1)))),
                t("Number 99", w -> aim(xyz(w, "Number 99: Utopic Dragon", 1), () -> List.of(proper(w.setup.grave("Number 39: Utopia", 0))))),
                always("Triverr (main adverse)", w -> play(xyz(w, "Stellarknight Triverr", 1), () -> w.setup.hand("Kuriboh", 1))),
                t("Valerifawn", w -> aim(mon(w, "Valerifawn, Mystical Beast of the Forest", 0), () -> {
                    w.setup.hand("Kuriboh", 0);
                    return List.of(w.setup.grave("Key Mouse", 0));
                })),
                t("Shogi Lance", w -> aim(mon(w, "Shogi Lance", 0), () -> List.of(mon(w, "Shogi Lance", 0)))),
                t("Virgil", w -> aim(mon(w, "Virgil, Rock Star of the Burning Abyss", 0), () -> {
                    w.setup.hand("Rubic, Malebranche of the Burning Abyss", 0);
                    return List.of(mon(w, "Beaver Warrior", 1));
                })),
                always("Toy Vendor", w -> play(fieldSpellTrap(w, "Toy Vendor"), () -> w.setup.hand("Kuriboh", 0))),
                t("Merlin (Terrain)", w -> play(mon(w, "Merlin", 0), () -> w.setup.deck("Noble Knight Medraut", 0))),
                always("Apoqliphort Towers", w -> play(mon(w, "Apoqliphort Towers", 0), () -> w.setup.hand("Kuriboh", 1))));
    }

    static CardInstance fieldSpellTrap(Wire w, String name) { return scale(w, name, 1); }

    static Play present(CardInstance c) { return new Play(c, () -> List.of()); }

    @TestFactory
    Stream<DynamicTest> procedures() {
        record Case(String name, java.util.function.Consumer<Wire> enable) {}
        return Stream.of(
                new Case("Canon the Melodious Diva", w -> mon(w, "Sonata the Melodious Diva", 0)),
                new Case("Superheavy Samurai Scales", w -> { mon(w, "Beaver Warrior", 1); mon(w, "Kuriboh", 1); }),
                new Case("Rubic, Malebranche of the Burning Abyss", w -> {}),
                new Case("U.A. Midfielder", w -> mon(w, "U.A. Goalkeeper", 0)),
                new Case("U.A. Goalkeeper", w -> mon(w, "U.A. Midfielder", 0))
        ).map(k -> DynamicTest.dynamicTest("procédure " + k.name(), () -> {
            Wire w = wire();
            CardInstance c = w.setup.hand(k.name(), 0);
            k.enable().accept(w);
            w.refresh();
            assertTrue(procedureButton(w, c) || w.isOffered(0, c.uid), "ni bouton de procédure ni effet : " + w.view[0].markersOf(c.uid));
            visibleToMe(w, c);
        }));
    }
}
