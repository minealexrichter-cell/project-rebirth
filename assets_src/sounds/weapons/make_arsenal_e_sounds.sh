# 1.10.0, block E: the sounds of the survivors' guns. Nothing is downloaded: the CC0 recordings already in the mod
# (docs/CREDITS.md), made higher, shorter and lighter than the guns of armor. Mono, 44.1 kHz, .ogg.
# Run from the project root: bash assets_src/sounds/weapons/make_arsenal_e_sounds.sh
set -e
O=src/main/resources/assets/projectrebirth/sounds/weapon
lighter() {
  local src="$1" factor="$2" len="$3" out="$4"
  ffmpeg -y -hide_banner -loglevel error -i "$O/$src.ogg" \
    -af "asetrate=44100*${factor},aresample=44100,highpass=f=180,atrim=0:${len},volume=-2dB,alimiter=limit=0.95:level=disabled,afade=t=out:st=$(awk -v l="$len" 'BEGIN{printf "%.3f", l*0.5}'):d=$(awk -v l="$len" 'BEGIN{printf "%.3f", l*0.5}')" \
    -ac 1 -c:a libvorbis -q:a 5 "$O/$out.ogg"
}
lighter assault_rifle_shot1 1.18 0.30 pistol_shot1
lighter assault_rifle_shot2 1.22 0.30 pistol_shot2
lighter assault_rifle_shot1 1.30 0.22 submachine_gun_shot1
lighter assault_rifle_shot2 1.34 0.22 submachine_gun_shot2
lighter battle_rifle_shot1 1.12 0.55 carbine_shot1
lighter battle_rifle_shot2 1.15 0.55 carbine_shot2
lighter assault_rifle_reload 1.15 1.20 pistol_reload
lighter assault_rifle_reload 1.08 1.40 submachine_gun_reload
lighter battle_rifle_reload 1.05 1.50 carbine_reload
lighter assault_rifle_empty 1.2 0.25 pistol_empty
lighter assault_rifle_empty 1.25 0.25 submachine_gun_empty
lighter battle_rifle_empty 1.1 0.28 carbine_empty
ls "$O" | grep -E "^(pistol|submachine|carbine)"

# the shield projector, synthesized: a rising tone as it switches on, a low hum, a crackle when hit, a falling tone going out
syn() { ffmpeg -y -hide_banner -loglevel error -f lavfi -i "$1" -af "$2" -ac 1 -ar 44100 -c:a libvorbis -q:a 5 "$O/$3.ogg"; }
syn "aevalsrc='0.5*sin(2*PI*(220*t+500*t*t))+0.15*sin(2*PI*(660*t+1500*t*t))':s=44100:d=0.6" "afade=t=in:d=0.05,afade=t=out:st=0.45:d=0.15" shield_up
syn "aevalsrc='0.35*sin(2*PI*110*t)+0.2*sin(2*PI*220*t)+0.08*sin(2*PI*330*t)':s=44100:d=2" "tremolo=f=6:d=0.3,afade=t=in:d=0.2,afade=t=out:st=1.8:d=0.2" shield_hum
syn "anoisesrc=color=white:duration=0.25:amplitude=0.7:seed=5" "highpass=f=1500,tremolo=f=60:d=0.8,afade=t=out:st=0.05:d=0.2,volume=-3dB" shield_hit
syn "aevalsrc='0.5*sin(2*PI*(700*t-400*t*t))':s=44100:d=0.7" "afade=t=out:st=0.3:d=0.4" shield_down
