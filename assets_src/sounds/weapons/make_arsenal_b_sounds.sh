# 1.10.0, block B: the sounds of the heavy machine gun and the heavy rifle. Nothing is downloaded: the shots, reloads and
# clicks are the CC0 recordings already in the mod (see docs/CREDITS.md), slowed down and made heavier; the spin of the
# barrels and the charge are synthesized. Mono, 44.1 kHz, .ogg. Needs ffmpeg.
# Run from the project root: bash assets_src/sounds/weapons/make_arsenal_b_sounds.sh
set -e
O=src/main/resources/assets/projectrebirth/sounds/weapon
T=$(mktemp -d)

# heavier: the pitch and speed lowered by the factor, the lows raised, the level brought back up without clipping
heavier() {
  local src="$1" factor="$2" bass="$3" len="$4" out="$5"
  ffmpeg -y -hide_banner -loglevel error -i "$O/$src.ogg" \
    -af "asetrate=44100*${factor},aresample=44100,bass=g=${bass}:f=110,atrim=0:${len},volume=3dB,alimiter=limit=0.95:level=disabled,afade=t=out:st=$(awk -v l="$len" 'BEGIN{printf "%.3f", l*0.6}'):d=$(awk -v l="$len" 'BEGIN{printf "%.3f", l*0.4}')" \
    -ac 1 -c:a libvorbis -q:a 5 "$O/$out.ogg"
  echo "$out: $(ffprobe -v error -show_entries format=duration -of csv=p=0 "$O/$out.ogg") s"
}

heavier assault_rifle_shot1 0.82 6 0.34 heavy_machine_gun_shot1
heavier assault_rifle_shot2 0.78 6 0.34 heavy_machine_gun_shot2
heavier battle_rifle_shot1 0.66 9 1.10 heavy_rifle_shot1
heavier battle_rifle_shot2 0.62 9 1.10 heavy_rifle_shot2
heavier battle_rifle_reload 0.85 3 1.80 heavy_machine_gun_reload
heavier battle_rifle_reload 0.78 4 1.95 heavy_rifle_reload
heavier assault_rifle_empty 0.80 2 0.30 heavy_machine_gun_empty
heavier battle_rifle_empty 0.72 2 0.32 heavy_rifle_empty

# the spin of the barrels: a motor hum with the clatter of the barrels, one second, seamless as a loop
ffmpeg -y -hide_banner -loglevel error \
  -f lavfi -i "sine=frequency=140:duration=1" -f lavfi -i "sine=frequency=280:duration=1" \
  -f lavfi -i "anoisesrc=color=brown:duration=1:amplitude=0.4" \
  -filter_complex "[0][1][2]amix=inputs=3:weights=1 0.5 0.6,tremolo=f=24:d=0.5,highpass=f=60,volume=14dB,alimiter=limit=0.9:level=disabled" \
  -ac 1 -ar 44100 -c:a libvorbis -q:a 5 "$O/heavy_machine_gun_spin.ogg"
# the charge of the heavy rifle: a whine rising over one and a half seconds
ffmpeg -y -hide_banner -loglevel error \
  -f lavfi -i "aevalsrc='0.35*sin(2*PI*(300*t+400*t*t))+0.12*sin(2*PI*(600*t+800*t*t))':s=44100:d=1.5" \
  -af "afade=t=in:d=0.1,afade=t=out:st=1.35:d=0.15,volume=-3dB,alimiter=limit=0.9:level=disabled" \
  -ac 1 -c:a libvorbis -q:a 5 "$O/heavy_rifle_charge.ogg"
rm -rf "$T"
ls -la "$O" | grep heavy
