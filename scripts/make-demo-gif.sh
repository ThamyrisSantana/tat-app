#!/usr/bin/env bash
# Turns the demo tour video from the "demo-media" branch into the README's GIF.
# Needs ffmpeg (the cloud container has it; GitHub's runners do not).
#   scripts/make-demo-gif.sh <tat-tour.mp4> [docs/assets/demo-tour.gif]
set -euo pipefail
in="$1"
out="${2:-docs/assets/demo-tour.gif}"
# 12 frames a second, 320 px wide, one palette made for this video, so it stays small and sharp.
filters="fps=12,scale=320:-1:flags=lanczos"
ffmpeg -loglevel error -y -i "$in" -vf "$filters,palettegen=max_colors=128:stats_mode=diff" /tmp/demo-palette.png
ffmpeg -loglevel error -y -i "$in" -i /tmp/demo-palette.png \
  -lavfi "$filters [x]; [x][1:v] paletteuse=dither=bayer:bayer_scale=5:diff_mode=rectangle" "$out"
ls -l "$out"
