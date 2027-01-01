#!/usr/bin/env bash
# Runs the live speech spike from the repository root (Git Bash): bash spikes/live-speech/run.sh <command> ...
# Not through the .bat of the distribution: cmd takes the | between the files for a pipe.
# Git Bash would take "a.wav|C:/b.wav" for a list of Unix paths and rewrite it.
export MSYS2_ARG_CONV_EXCL="*"
exec java -Xmx768m -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 $JOPT -cp "spikes/live-speech/build/install/live-speech-spike/lib/*" spike.MainKt "$@"
