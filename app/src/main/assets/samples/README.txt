Instrument samples for the held note.

Piano, guitar (nylon) and violin:
  Source: Musyng Kite soundfont, as rendered to single notes in
  https://github.com/gleitz/midi-js-soundfonts (MusyngKite folder).
  License: Creative Commons Attribution-ShareAlike 3.0 (https://creativecommons.org/licenses/by-sa/3.0/).
  These adapted sample files are shared under the same license.

Drum and clarinet:
  Source: FluidR3_GM soundfont by Frank Wen, as rendered to single notes in
  https://github.com/gleitz/midi-js-soundfonts (FluidR3_GM folder).
  License: Creative Commons Attribution 3.0 (https://creativecommons.org/licenses/by/3.0/us/).

Changes made for this app: converted to mono WAV (piano, guitar, violin: 24 kHz, one note every
3 semitones from C2 to C7; drum, clarinet: 22.05 kHz, every 4 semitones from C4 to C6), leading
silence removed, level evened out across notes, decaying notes trimmed with a fade, and sustained
notes (violin, clarinet) cut at a loop point with a baked crossfade so they can be held for any length.

index.txt: one line per file: instrument, MIDI note, loop start, loop end (in samples;
0 0 = plays once), file name.
