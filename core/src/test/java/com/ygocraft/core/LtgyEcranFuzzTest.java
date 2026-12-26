package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Fuzz « écran » de LTGY : deux clients (vue et invites seulement) ; boutons refusés, textes non traduits, cartes cachées. */
class LtgyEcranFuzzTest {
    private static final String[] COMMON = {"Dark Hole", "Mystical Space Typhoon", "Raigeki Break", "Monster Reborn", "Book of Moon", "Mirror Force", "Pot of Greed", "Mystic Tomato", "Ring of Destruction", "Snatch Steal"};
    private static final long[] A = {76902476L, 31533704L, 67922702L, 4417407L, 30811116L, 66200210L, 22110647L, 83054225L, 70875955L, 6260554L, 40424929L, 70946699L, 71068247L, 75797046L, 54813225L, 71098407L, 67692580L, 65758454L, 30608985L, 44717069L, 6840573L, 6148016L, 18114794L, 65393205L, 3492538L};
    private static final long[] B = {79867938L, 5361647L, 32750341L, 68144350L, 4549095L, 23232295L, 59627393L, 85121942L, 20032555L, 56427559L, 92821268L, 29216967L, 55204071L, 81587028L, 88120966L, 75574498L, 1969506L, 45725480L, 44487250L, 45939611L};
    private static final long[] C = {93294869L, 39699564L, 66084673L, 92572371L, 58504745L, 19059929L, 33665663L, 49785720L, 37364101L, 54149433L, 7092142L, 88754763L, 10275411L, 38180759L, 74852810L, 70089580L, 92142169L, 54582424L, 18322364L, 39399168L};
    private static final long[] D = {71923655L, 70101178L, 7500772L, 28577986L, 28754338L, 50449881L, 72932673L, 75180828L, 49202331L, 13030280L, 86848580L, 3814632L, 52182715L, 12275533L, 77631175L, 28637168L, 18444902L, 93087299L, 82050203L, 63630268L};
    private static final long[] E = {88177324L, 47660516L, 2407234L, 73445448L, 66970002L, 92365601L, 29353756L, 94766498L, 20154092L, 67559101L, 93543806L, 54366836L, 80764541L, 16259549L, 53244294L, 89642993L, 16037007L, 42421606L, 89516305L, 847915L};
    private static final long[] F = {65961085L, 91350799L, 46448938L, 79759367L, 13391185L, 7452945L, 43841694L, 32542011L, 41309158L, 19667590L, 72710085L, 27971137L, 17377751L, 14152862L, 83272895L, 45651298L, 2191144L, 11398059L, 37241623L, 17932494L};
    private static final long[] G = {6483224L, 32872833L, 90238142L, 53027855L, 90411554L, 26400609L, 53804307L, 89399912L, 85909450L, 19337371L, 5325424L, 91020571L, 27415516L, 53797637L, 89185742L, 44509898L, 25788011L, 15561463L, 19012345L, 68937720L};
    private static final long[] H = {57782164L, 26329679L, 78358521L, 4756629L, 94203886L, 92609670L, 28194325L, 76419637L, 41147577L, 23454876L, 30741334L, 15914410L, 43694481L, 31563350L, 44663232L, 84877802L, 54635862L, 51960178L, 27632240L, 30585393L};

    private static void play(long seed, long[] lot, String help) {
        List<CardData> main = new ArrayList<>(), extra = new ArrayList<>();
        for (long id : lot) {
            CardData c = RealDuel.catalog().get(id);
            (c.isExtraDeck() ? extra : main).add(c);
        }
        String[] helpers = help.split(";");
        Bp01WireFuzzTest.fuzz(15, seed, rng -> {
            List<Long> m = new ArrayList<>(), x = new ArrayList<>();
            while (m.size() < 40) {
                int r = rng.nextInt(10);
                CardData c = r < 6 ? main.get(rng.nextInt(main.size()))
                        : RealDuel.card(r < 8 ? helpers[rng.nextInt(helpers.length)] : COMMON[rng.nextInt(COMMON.length)]);
                if (!c.isExtraDeck()) m.add(c.id());
            }
            int from = extra.isEmpty() ? 0 : rng.nextInt(extra.size());
            while (!extra.isEmpty() && x.size() < 15) x.add(extra.get((from + x.size()) % extra.size()).id());
            return new DuelDeck(m, x);
        });
    }

    @Test
    void lotA() { play(930000, A, "Summoned Skull;Gemini Elf;Geargiano;Geargiano Mk-II;Mystical Elf"); }

    @Test
    void lotB() { play(930100, B, "Gagaga Magician;Summoned Skull;Celtic Guardian;Giant Soldier of Stone"); }

    @Test
    void lotC() { play(930200, C, "Brotherhood of the Fire Fist - Bear;Fire Formation - Tenki;Fire King Avatar Barong;Root Water;Gaia The Fierce Knight;Gagaga Cowboy"); }

    @Test
    void lotD() { play(930300, D, "Mermail Abyssgunde;Mermail Abyssturge;Poseidra, the Atlantean Dragon;Atlantean Dragoons;Root Water"); }

    @Test
    void lotE() { play(930400, E, "Chronomaly Crystal Skull;Number 39: Utopia;Summoned Skull;Gagaga Magician"); }

    @Test
    void lotF() { play(930500, F, "Spellbook of Secrets;Spellbook of Power;Madolche Puddingcess;Madolche Magileine;Noble Knight Artorigus;Noble Arms - Gallatin;Gogogo Giant"); }

    @Test
    void lotG() { play(930600, G, "Harpie Lady;Elegant Egotist;Blue-Eyes White Dragon;Mystical Elf;Root Water"); }

    @Test
    void lotH() { play(930700, H, "Heroic Challenger - Double Lance;Constellar Pollux;Gagaga Magician;Fairy Cheer Girl;Evilswarm Heliotrope"); }
}
