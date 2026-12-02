package com.ygocraft.core.duel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Salon d'attente avant un duel (Table de duel, Duel Disk) : 1v1 (2 places) ou 2v2 (4 places, docs/TAG_DUEL.md). Chaque
 * joueur choisit son équipe (en 2v2) puis se déclare « Prêt » ; le duel peut partir quand toutes les places sont
 * prises, que chaque équipe est complète et que tout le monde est prêt. Toute arrivée, tout départ ou tout changement
 * d'équipe annule les « Prêt » : personne ne part dans un duel dont la composition a changé sans le voir.
 *
 * <p>Classe pure (pas de Minecraft) ; le mod l'utilise sur le thread serveur. Les erreurs sont des clés de traduction.</p>
 */
public final class DuelLobby {
    public enum Mode {
        ONE_VS_ONE(2), TAG(4);
        public final int places;
        Mode(int places) { this.places = places; }
        public int perTeam() { return places / 2; }
    }

    public static final String E_FULL = "ygocraft.lobby.error.full";
    public static final String E_NOT_MEMBER = "ygocraft.lobby.error.not_member";
    public static final String E_TEAM_FULL = "ygocraft.lobby.error.team_full";
    public static final String E_NO_TEAM = "ygocraft.lobby.error.no_team";
    public static final String E_BAD_TEAM = "ygocraft.lobby.error.bad_team";

    /** Un participant : {@code team} = 0, 1, ou -1 (pas encore choisie). */
    public record Member(UUID id, String name, int team, boolean ready) {}

    private final Mode mode;
    private final Map<UUID, Member> members = new LinkedHashMap<>();   // ordre d'arrivée = ordre de jeu dans l'équipe

    public DuelLobby(Mode mode) { this.mode = mode; }

    public Mode mode() { return mode; }

    public List<Member> members() { return List.copyOf(members.values()); }

    public boolean contains(UUID id) { return members.containsKey(id); }

    /** @return null si accepté, sinon une clé d'erreur. En 1v1, l'équipe est donnée d'office (0 puis 1). */
    public String join(UUID id, String name) {
        if (members.containsKey(id)) return null;
        if (members.size() >= mode.places) return E_FULL;
        int team = -1;
        if (mode == Mode.ONE_VS_ONE) team = teamSize(0) == 0 ? 0 : 1;
        members.put(id, new Member(id, name, team, false));
        unreadyAll();
        return null;
    }

    public void leave(UUID id) {
        if (members.remove(id) != null) unreadyAll();
    }

    /** 2v2 : rejoindre l'équipe 0 ou 1 (2 places chacune). Le joueur passe en fin d'ordre de jeu de cette équipe. */
    public String chooseTeam(UUID id, int team) {
        Member m = members.get(id);
        if (m == null) return E_NOT_MEMBER;
        if (team != 0 && team != 1) return E_BAD_TEAM;
        if (m.team() == team) return null;
        if (mode == Mode.ONE_VS_ONE) return E_BAD_TEAM;               // 1v1 : équipes données d'office
        if (teamSize(team) >= mode.perTeam()) return E_TEAM_FULL;
        members.remove(id);                                         // en fin d'ordre
        members.put(id, new Member(id, m.name(), team, false));
        unreadyAll();
        return null;
    }

    public String setReady(UUID id, boolean ready) {
        Member m = members.get(id);
        if (m == null) return E_NOT_MEMBER;
        if (ready && m.team() < 0) return E_NO_TEAM;
        members.put(id, new Member(id, m.name(), m.team(), ready));
        return null;
    }

    /** Toutes les places prises, les deux équipes complètes, tout le monde prêt. */
    public boolean canStart() {
        return members.size() == mode.places && teamSize(0) == mode.perTeam() && teamSize(1) == mode.perTeam()
                && members.values().stream().allMatch(Member::ready);
    }

    /** Joueurs de l'équipe, dans l'ordre de jeu (le premier joue le premier tour de l'équipe). */
    public List<UUID> team(int team) {
        List<UUID> out = new ArrayList<>();
        for (Member m : members.values()) if (m.team() == team) out.add(m.id());
        return out;
    }

    private int teamSize(int team) { return (int) members.values().stream().filter(m -> m.team() == team).count(); }

    private void unreadyAll() {
        members.replaceAll((k, m) -> new Member(m.id(), m.name(), m.team(), false));
    }
}
