# 1.10.0, block D: the sounds of the vibro machete and the hydraulic hammer. Nothing is downloaded: the swish, the buzz of the
# blade, the hiss of the hydraulics and the thud are synthesized; the boom of the hammer on the ground is the CC0 shotgun
# recording of the mod (docs/CREDITS.md), slowed far down. Mono, 44.1 kHz, .ogg.
# Run from the project root: bash assets_src/sounds/weapons/make_arsenal_d_sounds.sh
set -e
O=src/main/resources/assets/projectrebirth/sounds/weapon
enc() { ffmpeg -y -hide_banner -loglevel error "$@" -ac 1 -ar 44100 -c:a libvorbis -q:a 5; }

# the machete: a swish of air with the buzz of the vibrating edge
for i in 1 2; do
  enc -f lavfi -i "anoisesrc=color=white:duration=0.3:amplitude=0.5:seed=$((30+i))" \
      -f lavfi -i "aevalsrc='0.25*sin(2*PI*($((160+i*20))+40*sin(2*PI*30*t))*t)':s=44100:d=0.3" \
      -filter_complex "[0]bandpass=f=$((1800+i*400)):width_type=o:w=1.5,volume=8dB[w];[w][1]amix=inputs=2:normalize=0,afade=t=in:d=0.08,afade=t=out:st=0.15:d=0.15,alimiter=limit=0.9:level=disabled" \
      "$O/vibro_machete_shot$i.ogg"
done
# the hammer: the hiss of the hydraulics and a thud
for i in 1 2; do
  enc -f lavfi -i "anoisesrc=color=pink:duration=0.6:amplitude=0.5:seed=$((40+i))" \
      -f lavfi -i "aevalsrc='0.9*sin(2*PI*$((55+i*5))*t)*exp(-9*t)':s=44100:d=0.6" \
      -filter_complex "[0]highpass=f=2500,afade=t=in:d=0.02,afade=t=out:st=0.1:d=0.25,volume=-4dB[h];[1]adelay=280|280[t];[h][t]amix=inputs=2:normalize=0,volume=6dB,alimiter=limit=0.95:level=disabled" \
      "$O/hydraulic_hammer_shot$i.ogg"
done
# the hammer on the ground: the shotgun slowed far down, deep and long
enc -i "$O/combat_shotgun_shot1.ogg" -af "asetrate=44100*0.4,aresample=44100,bass=g=12:f=80,atrim=0:1.4,volume=4dB,alimiter=limit=0.95:level=disabled,afade=t=out:st=0.6:d=0.8" \
    "$O/hydraulic_hammer_slam.ogg"
# their empty and reload sounds are never heard (no rounds); a short click keeps the set of three complete
for w in vibro_machete hydraulic_hammer; do
  enc -i "$O/assault_rifle_empty.ogg" -af "atrim=0:0.2" "$O/${w}_empty.ogg"
  cp "$O/${w}_empty.ogg" "$O/${w}_reload.ogg"
done
ls "$O" | grep -E "vibro|hydraulic"
