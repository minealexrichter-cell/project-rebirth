# 1.10.0, block C: the sounds of the grenade launcher, the rocket launcher and the flamethrower. Nothing is downloaded:
# the thumps, reloads and clicks are the CC0 recordings already in the mod (see docs/CREDITS.md), slowed down and made
# heavier; the rush of a rocket, the roar of the flamethrower and the lock-on beep are synthesized. Mono, 44.1 kHz, .ogg.
# Run from the project root: bash assets_src/sounds/weapons/make_arsenal_c_sounds.sh
set -e
O=src/main/resources/assets/projectrebirth/sounds/weapon
T=$(mktemp -d)

heavier() {
  local src="$1" factor="$2" bass="$3" len="$4" out="$5" dir="${6:-$O}"
  ffmpeg -y -hide_banner -loglevel error -i "$O/$src.ogg" \
    -af "asetrate=44100*${factor},aresample=44100,bass=g=${bass}:f=100,atrim=0:${len},volume=3dB,alimiter=limit=0.95:level=disabled,afade=t=out:st=$(awk -v l="$len" 'BEGIN{printf "%.3f", l*0.6}'):d=$(awk -v l="$len" 'BEGIN{printf "%.3f", l*0.4}')" \
    -ac 1 -c:a libvorbis -q:a 5 "$dir/$out.ogg"
}

# the grenade launcher: a deep thump
heavier combat_shotgun_shot1 0.55 10 0.60 grenade_launcher_shot1
heavier combat_shotgun_shot2 0.52 10 0.60 grenade_launcher_shot2
heavier combat_shotgun_reload 0.80 3 0.30 grenade_launcher_reload
heavier combat_shotgun_empty 0.80 2 0.25 grenade_launcher_empty
# the rocket launcher: a thump and the rush of the motor
heavier battle_rifle_shot1 0.45 8 0.50 thump1 "$T"
heavier battle_rifle_shot2 0.43 8 0.50 thump2 "$T"
for i in 1 2; do
  ffmpeg -y -hide_banner -loglevel error -i "$T/thump$i.ogg" \
    -f lavfi -i "anoisesrc=color=pink:duration=1.3:amplitude=0.6:seed=$i" \
    -filter_complex "[1]bandpass=f=900:width_type=o:w=2,afade=t=in:d=0.05,afade=t=out:st=0.5:d=0.8,volume=6dB[r];[0][r]amix=inputs=2:duration=longest:normalize=0,alimiter=limit=0.95:level=disabled" \
    -ac 1 -ar 44100 -c:a libvorbis -q:a 5 "$O/rocket_launcher_shot$i.ogg"
done
heavier battle_rifle_reload 0.70 4 2.20 rocket_launcher_reload
heavier battle_rifle_empty 0.70 2 0.32 rocket_launcher_empty
# the lock-on: two short beeps
ffmpeg -y -hide_banner -loglevel error -f lavfi -i "aevalsrc='0.4*sin(2*PI*1600*t)*(lt(mod(t\,0.16)\,0.09))':s=44100:d=0.32" \
  -af "afade=t=out:st=0.28:d=0.04" -ac 1 -c:a libvorbis -q:a 5 "$O/rocket_launcher_lock.ogg"
# the flamethrower: a roar of noise that flutters
for i in 1 2; do
  ffmpeg -y -hide_banner -loglevel error -f lavfi -i "anoisesrc=color=brown:duration=0.5:amplitude=0.8:seed=$((i+10))" \
    -f lavfi -i "anoisesrc=color=white:duration=0.5:amplitude=0.08:seed=$((i+20))" \
    -filter_complex "[0]lowpass=f=900,tremolo=f=$((17+i*3)):d=0.35[a];[1]highpass=f=3000[b];[a][b]amix=inputs=2:normalize=0,afade=t=in:d=0.04,afade=t=out:st=0.35:d=0.15,volume=8dB,alimiter=limit=0.9:level=disabled" \
    -ac 1 -ar 44100 -c:a libvorbis -q:a 5 "$O/flamethrower_shot$i.ogg"
done
heavier assault_rifle_reload 0.85 3 1.60 flamethrower_reload
heavier assault_rifle_empty 0.90 2 0.28 flamethrower_empty
rm -rf "$T"
for f in grenade_launcher rocket_launcher flamethrower; do ls "$O" | grep "^$f"; done
