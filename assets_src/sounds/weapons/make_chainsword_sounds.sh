# Owner's change after 1.10 block F: the vibro machete became a chain sword (item id vibro_machete kept). Its blow: the motor
# revs up, the chain grinds. Synthesized, nothing downloaded. Mono, 44.1 kHz, .ogg.
# Run from the project root: bash assets_src/sounds/weapons/make_chainsword_sounds.sh
set -e
O=src/main/resources/assets/projectrebirth/sounds/weapon
enc() { ffmpeg -y -hide_banner -loglevel error "$@" -ac 1 -ar 44100 -c:a libvorbis -q:a 5; }
for i in 1 2; do
  # a two-stroke motor: a sawtooth whose pitch climbs, with the rattle of the chain over it
  enc -f lavfi -i "aevalsrc='0.45*(2*mod((70+$((i*8))+160*t*t)*t\,1)-1)':s=44100:d=0.45" \
      -f lavfi -i "anoisesrc=color=white:duration=0.45:amplitude=0.5:seed=$((50+i))" \
      -filter_complex "[0]lowpass=f=1800,tremolo=f=38:d=0.6[m];[1]bandpass=f=3200:width_type=o:w=1.2,tremolo=f=70:d=0.9,volume=3dB[c];[m][c]amix=inputs=2:normalize=0,afade=t=in:d=0.03,afade=t=out:st=0.3:d=0.15,alimiter=limit=0.92:level=disabled" \
      "$O/vibro_machete_shot$i.ogg"
done
ls "$O" | grep vibro
