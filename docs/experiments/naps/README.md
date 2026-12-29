# Naps with closed eyes

The owner saw partners asleep with open eyes, and a Blastoise that attacked under its own Zzz.

- **Open eyes:** 306 of the 759 posers in Cobblemon 1.8.4 have no sleep pose. The mod sent the Zzz anyway. Now the client holds the first instant of the species' own blink, which 280 of those posers use. A species where it finds no blink shows no Zzz.
- **Zzz during an attack:** it was a loose particle that lived 2.25 seconds after the partner woke up. Now the client draws the letters from the sleep pose, so both end together.

![Asleep and then attacking](asleep-then-attack.jpg)

Pikachu has a sleep pose. Eevee and Ninetales do not. Each one gets the attack order in the middle of its nap. The script also films Blastoise, which sometimes stops too close to the camera.

```sh
python3 tools/nap/film.py
```

The script checks that each nap ends before the cast. Open the pictures too: a first version logged closed eyes while Eevee's were open.
