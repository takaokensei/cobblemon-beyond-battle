package dev.companions;

import dev.companions.action.MoveCatalog;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WheelMovesTest {
    @Test void everyOfferedMoveReachesTheExistingServerParser() {
        for (var move : MoveCatalog.INSTANCE.all()) {
            String phrase = WheelMoves.phrase(move.getId());
            if (move == MoveCatalog.INSTANCE.getCUT()) {
                assertNull(phrase);
                continue;
            }
            assertNotNull(phrase);
            var order = Orders.INSTANCE.parseOrder(phrase, List.of(), false, 1f);
            assertEquals(Intent.EXECUTE, order.getIntent(), phrase);
            assertEquals(move.getId(), order.getMoveId(), phrase);
        }
        assertNull(WheelMoves.phrase("not_a_move"));
    }

    @Test void everySectorHasItsOwnKeyAndNeutralGapsAtEveryScale() {
        for (int width : new int[]{320, 427, 854, 1920}) {
            int height = Math.max(240, width * 9 / 16);
            for (int moves = 0; moves <= 6; moves++) {
                var wheel = WheelMoves.layout(width, height, moves);
                double radius = WheelMoves.MID * wheel.scale();
                assertEquals(Math.min(4, moves), wheel.count());
                assertTrue(wheel.cy() + wheel.scale() * 112 < height - 45);
                assertTrue(wheel.cy() - wheel.scale() * 112 > 0);
                assertEquals(0, wheel.pick(width / 2, height / 2));
                assertEquals(WheelMoves.FIELD, wheel.pick(wheel.cx(), wheel.cy() - 29 * wheel.scale()));
                int units = 0;
                for (int key = 1; key <= 4 + wheel.count(); key++) {
                    units += wheel.span(key);
                    double a = wheel.angle(key);
                    assertEquals(key, wheel.pick(wheel.cx() + radius * Math.sin(a), wheel.cy() - radius * Math.cos(a)));
                    double gap = a + wheel.span(key) * Math.PI / 16;
                    assertEquals(0, wheel.pick(wheel.cx() + radius * Math.sin(gap), wheel.cy() - radius * Math.cos(gap)));
                }
                assertEquals(16, units);
            }
        }
    }
}
