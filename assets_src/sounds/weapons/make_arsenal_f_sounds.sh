# 1.10.0, block F: the sounds of the energy weapons, all synthesized (nothing downloaded). Mono, 44.1 kHz, .ogg.
# Run from the project root: bash assets_src/sounds/weapons/make_arsenal_f_sounds.sh
set -e
O=src/main/resources/assets/projectrebirth/sounds/weapon
syn() { ffmpeg -y -hide_banner -loglevel error -f lavfi -i "$1" -af "$2" -ac 1 -ar 44100 -c:a libvorbis -q:a 5 "$O/$3.ogg"; }
# rail rifle: a hard crack with a falling electric tail and a ring of metal
syn "aevalsrc='0.8*exp(-30*t)*(random(0)*2-1)+0.6*exp(-5*t)*sin(2*PI*(1800*t-1400*t*t))+0.3*exp(-3*t)*sin(2*PI*95*t)':s=44100:d=0.9" "highpass=f=60,afade=t=out:st=0.6:d=0.3,alimiter=limit=0.95:level=disabled" rail_rifle_shot1
syn "aevalsrc='0.8*exp(-28*t)*(random(1)*2-1)+0.6*exp(-5*t)*sin(2*PI*(1650*t-1300*t*t))+0.3*exp(-3*t)*sin(2*PI*90*t)':s=44100:d=0.9" "highpass=f=60,afade=t=out:st=0.6:d=0.3,alimiter=limit=0.95:level=disabled" rail_rifle_shot2
# the whine of a charge: two seconds rising
syn "aevalsrc='0.35*sin(2*PI*(200*t+450*t*t))+0.12*sin(2*PI*(400*t+900*t*t))':s=44100:d=2" "tremolo=f=12:d=0.2,afade=t=in:d=0.1,afade=t=out:st=1.85:d=0.15" rail_rifle_charge
# cell connected: a click and a short rising hum
syn "aevalsrc='0.7*exp(-60*t)*(random(2)*2-1)+0.3*gt(t,0.15)*exp(-4*(t-0.15))*sin(2*PI*(300*t+300*t*t))':s=44100:d=0.8" "highpass=f=120,afade=t=out:st=0.6:d=0.2" rail_rifle_reload
syn "aevalsrc='0.5*exp(-80*t)*(random(3)*2-1)+0.15*exp(-20*t)*sin(2*PI*160*t)':s=44100:d=0.25" "highpass=f=300" rail_rifle_empty
# arc emitter: a buzzing crackle
syn "anoisesrc=color=white:duration=0.3:amplitude=0.8:seed=11" "highpass=f=900,tremolo=f=90:d=0.9,afade=t=out:st=0.1:d=0.2,volume=-1dB" arc_emitter_shot1
syn "anoisesrc=color=pink:duration=0.3:amplitude=0.8:seed=12" "highpass=f=700,tremolo=f=120:d=0.9,afade=t=out:st=0.1:d=0.2" arc_emitter_shot2
syn "aevalsrc='0.6*exp(-60*t)*(random(4)*2-1)+0.25*gt(t,0.12)*exp(-5*(t-0.12))*sin(2*PI*(400*t+250*t*t))':s=44100:d=0.7" "highpass=f=150,afade=t=out:st=0.5:d=0.2" arc_emitter_reload
syn "aevalsrc='0.4*exp(-70*t)*(random(5)*2-1)+0.12*exp(-25*t)*sin(2*PI*220*t)':s=44100:d=0.25" "highpass=f=300" arc_emitter_empty
# a failing energy weapon: sputtering sparks and a dying tone
syn "anoisesrc=color=white:duration=0.6:amplitude=0.6:seed=21" "highpass=f=1200,tremolo=f=25:d=1,afade=t=out:st=0.3:d=0.3" energy_fault
ls "$O" | grep -E "^(rail|arc|energy)"
