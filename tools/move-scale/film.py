"""Run from the repo root with one or more move-scale-run/screenshots directories.
Later complete pairs replace earlier takes. Requires ffmpeg with drawtext and libx264.
"""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory
import re
import sys

PAIRS = re.findall(r'pair\("(\w+)", "(\w+)", "(\w+)"\)',
                   Path(__file__).with_name('MoveScaleProbe.java').read_text())
NAMES = """Water Gun|Dragon Breath|Shadow Ball|Psychic|Sludge Bomb|String Shot|Solar Beam|Rock Slide|Bulldoze|Body Slam|Bullet Punch|Close Combat|Crunch|Ice Beam|Flamethrower|Thunderbolt|Thunder|Hydro Pump|Disarming Voice"""
TITLES = {name.lower().replace(' ', ''): name for name in NAMES.split('|')}
OUT = Path('docs/experiments/move-scale')


def inputs(move, roots):
    for root in reversed(roots):
        patterns = [str(root / f'scale_{move}_{side}_%03d.png') for side in ('small', 'large')]
        if all(Path(p % age).exists() for p in patterns for age in range(8, 93, 2)):
            return patterns
    raise SystemExit(f'Incomplete pair for {move}')


def label(text, x, color):
    return f"drawtext=font=Sans:text='{text}':fontsize=17:fontcolor={color}:x={x}:y=8"


def film(roots, tmp):
    OUT.mkdir(parents=True, exist_ok=True)
    playlist = tmp / 'clips.txt'
    for move, small, large in PAIRS:
        left, right = inputs(move, roots)
        a, b = small.title(), large.title()
        if small == large:
            a += '  0.65x'
            b += '  1.45x'
        filters = ('[0:v]scale=400:224,setsar=1[l];[1:v]scale=400:224,setsar=1[r];'
                   '[l][r]hstack,pad=800:256:0:32:color=0x102136,' +
                   ','.join([label(a, '12', 'white'), label(TITLES[move], '(w-tw)/2', '0x73e5ff'),
                             label(b, 'w-tw-12', 'white')]))
        clip = tmp / f'{move}.mp4'
        cmd = ['ffmpeg', '-loglevel', 'error', '-filter_complex_threads', '2']
        for side, pattern in enumerate((left, right)):
            sequence = str(tmp / f'{move}_{side}_%03d.png')
            for frame, age in enumerate(range(8, 93, 2)):
                Path(sequence % frame).symlink_to(pattern % age)
            cmd += ['-framerate', '16', '-i', sequence]
        run(cmd + ['-filter_complex', filters, '-an', '-c:v', 'libx264', '-threads', '2',
                   '-crf', '26', '-pix_fmt', 'yuv420p', str(clip)], check=True)
        with playlist.open('a') as listing:
            print(f"file '{clip.name}'", file=listing)
    run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'concat', '-i', str(playlist),
         '-c', 'copy', '-movflags', '+faststart', str(OUT / 'comparison.mp4')], check=True)


if __name__ == '__main__':
    with TemporaryDirectory() as folder:
        film([Path(r).resolve() for r in sys.argv[1:]], Path(folder))
