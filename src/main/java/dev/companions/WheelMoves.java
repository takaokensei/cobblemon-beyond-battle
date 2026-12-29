package dev.companions;

import dev.companions.action.MoveCatalog;

// Geometry is shared by the renderer and input. Each missing diagonal gives half its
// area to each neighbour, so the four cardinal directions never change meaning.
record WheelMoves(int cx, int cy, float scale, int count) {
    static final int PAGE = 4, FIELD = 9, INNER = 48, OUTER = 106, MID = 77;
    private static final double UNIT = Math.PI / 8;

    static WheelMoves layout(int width, int height, int leftOnPage) {
        // Include the 6px lift and a margin above the survival HUD at minimum GUI size.
        float scale = Math.min(1.6f, Math.min(width - 8, height - 50) / 228f);
        int cy = Math.min(height / 2, height - 46 - (int) Math.ceil(114 * scale));
        return new WheelMoves(width / 2, cy, scale, Math.min(leftOnPage, PAGE));
    }

    private int left(int key) {
        return key <= 4 && (key + 2) % 4 >= count ? 2 : 1;
    }

    private int right(int key) {
        return key <= 4 && key > count ? 2 : 1;
    }

    int span(int key) {
        return left(key) + right(key);
    }

    double angle(int key) {
        int axis = key <= 4 ? (key - 1) * 4 : (key - 5) * 4 + 2;
        return (axis + (right(key) - left(key)) * 0.5) * UNIT;
    }

    int pick(double mx, double my) {
        double x = (mx - cx) / scale, y = (my - cy) / scale;
        if (Math.abs(x) < 30 && Math.abs(y + 29) < 7) return FIELD;
        double radius = Math.hypot(x, y);
        if (radius < INNER || radius >= OUTER + 6) return 0;
        double direction = Math.atan2(x, -y);
        for (int key = 1; key <= 4 + count; key++) {
            double delta = Math.abs(Math.IEEEremainder(direction - angle(key), 2 * Math.PI));
            if (delta < span(key) * UNIT / 2 - 0.018) return key;
        }
        return 0;
    }

    // Only literal IDs from the attack catalog. Display names and nicknames never become commands.
    static String phrase(String id) {
        var spec = MoveCatalog.INSTANCE.get(id);
        if (spec == null || !(spec.getOfficialEffect() || spec == MoveCatalog.INSTANCE.getFLAMETHROWER()
                || spec == MoveCatalog.INSTANCE.getSOLAR_BEAM() || spec == MoveCatalog.INSTANCE.getSURF()
                || spec == MoveCatalog.INSTANCE.getWATERFALL() || spec == MoveCatalog.INSTANCE.getHYPER_BEAM())) return null;
        return "usa " + spec.getId();
    }
}
