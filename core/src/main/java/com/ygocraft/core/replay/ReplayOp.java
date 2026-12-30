package com.ygocraft.core.replay;

/** Commandes de relecture (écran du client). */
public final class ReplayOp {
    private ReplayOp() {}

    public static final int START = 0, PREVIOUS = 1, NEXT = 2, NEXT_TURN = 3, BACK_MANY = 4, FORWARD_MANY = 5;
    public static final int MANY = 5;

    /** Image visée depuis {@code index} parmi {@code turns} (numéro de tour de chaque image). */
    public static int target(int op, int index, java.util.List<Integer> turns) {
        int last = turns.size() - 1;
        return switch (op) {
            case START -> 0;
            case PREVIOUS -> Math.max(0, index - 1);
            case NEXT -> Math.min(last, index + 1);
            case BACK_MANY -> Math.max(0, index - MANY);
            case FORWARD_MANY -> Math.min(last, index + MANY);
            case NEXT_TURN -> {
                int i = index;
                while (i < last && turns.get(i).equals(turns.get(index))) i++;
                yield i;
            }
            default -> index;
        };
    }
}
