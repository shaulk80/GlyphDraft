#!/usr/bin/env bash
# The cutting rules over the 5 minute files, one table per model and file in data/spike-readings/m14. A table that is
# there is not made again, so a stopped sweep goes on where it was. Run from the repository root (Git Bash):
#   bash spikes/live-speech/sweep.sh [base] [small]
# Environment: SPEECH_FILES (names without .wav) and SPEECH_FOLDER, RULES.
folder="${SPEECH_FOLDER:-C:/Vibe/z_tmp/GlyphDraftTests/Speech/long-orders}"
files="${SPEECH_FILES:-en-own1 ru-own1 de-syn1 es-syn1 zh-syn1}"
rules="${RULES:-piece5:pause=.5;piece3:pause=.3;piece3i2:pause=.3,interim=2;grow5:pause=.5,commit=15;grow5i2:pause=.5,commit=15,interim=2;grow5i3:pause=.5,commit=15,interim=3;grow5i3level:pause=.5,commit=15,interim=3,vad=0}"
out=data/spike-readings/m14
run="bash spikes/live-speech/run.sh"
mkdir -p "$out"
for model in ${@:-base small}; do
    for name in $files; do
        table="$out/sweep-$model-$name.tsv"
        if [ -f "$table" ]; then
            echo "$table is there"
            continue
        fi
        if $run file "$model" "$folder/$name.wav" > "$table.part" && $run live "$model" "$rules" "$folder/$name.wav" >> "$table.part"; then
            mv "$table.part" "$table"
            echo "$table"
        else
            echo "FAILED: $model $name, see $table.part"
        fi
    done
done
