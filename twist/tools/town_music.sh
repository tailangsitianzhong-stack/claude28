#!/bin/bash
# town_music.sh <film.mp4> <voice.wav> <music> <out.mp4>: lays music under the voice; it goes down a little more while the voice speaks. The pictures stay as they are.
set -e
L=$(ffprobe -v error -select_streams v -show_entries stream=duration -of csv=p=0 "$1")
bed="[2:a]aresample=48000,aformat=channel_layouts=stereo,atrim=0:$L,volume=-3.5dB,equalizer=f=2200:t=q:w=0.8:g=-4[m];[1:a]aresample=48000,asplit[v][key];[m][key]sidechaincompress=threshold=0.04:ratio=2:attack=30:release=350:knee=4,afade=t=in:d=0.05,afade=t=out:st=$(echo "$L - 0.5" | bc):d=0.5"
[ -n "$BED" ] && ffmpeg -y -v error -i "$1" -i "$2" -i "$3" -filter_complex "$bed[b];[v]anullsink" -map "[b]" "$BED"
ffmpeg -y -v error -i "$1" -i "$2" -i "$3" -filter_complex "$bed[b];[v][b]amix=inputs=2:normalize=0:duration=longest,alimiter=limit=.84:level=false,atrim=0:$L[a]" -map 0:v -map "[a]" -c:v copy -c:a aac -b:a 192k -movflags +faststart "$4"
