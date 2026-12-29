package dev.companions;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WheelChoiceTest {
    @Test void numberAndMouseChooseTheSameCommands() {
        String[] phrases = {"busca", "segue", "fica", "vem"};
        for (int moves = 0; moves <= 4; moves++) {
            var wheel = WheelMoves.layout(640, 360, moves);
            for (var choice : WheelChoice.values()) {
                double direction = choice.ordinal() * Math.PI / 2;
                assertEquals(choice.ordinal() + 1, wheel.pick(wheel.cx() + 90 * Math.sin(direction),
                    wheel.cy() - 90 * Math.cos(direction)));
                assertEquals(phrases[choice.ordinal()], choice.phrase);
            }
        }
    }

    @Test void neutralClicksDoNotIssueOrders() {
        var wheel = WheelMoves.layout(640, 360, 0);
        assertEquals(0, wheel.pick(wheel.cx(), wheel.cy()));
        assertEquals(0, wheel.pick(wheel.cx() + 13, wheel.cy() - 10));
        assertEquals(0, wheel.pick(wheel.cx() - 78, wheel.cy() + 78));
        assertEquals(0, wheel.pick(wheel.cx(), wheel.cy() + 160));
    }
}
