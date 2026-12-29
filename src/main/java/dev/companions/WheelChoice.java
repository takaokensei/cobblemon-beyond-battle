package dev.companions;

enum WheelChoice {
    FETCH("busca"), FOLLOW("segue"), STAY("fica"), COME("vem");

    final String phrase;

    WheelChoice(String phrase) {
        this.phrase = phrase;
    }
}
