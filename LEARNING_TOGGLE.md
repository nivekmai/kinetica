# Combined learning and autocorrect toggle (v30)

Choose **Learning/autocorrect** as the action for any edge swipe. The
same action is available to chords and shortcut rows, and as
`:toggle_learning_autocorrect` in alternate lists.

The first activation pauses personal word counts, capitalization votes and phrase
updates (including weight slides and undo-driven changes), and turns off automatic
tap-word correction/capitalization. It does not erase learned words, switch the
layout/language, disable suggestions, or stop literal typing. Sentence-start shift
still follows its own setting. Swipe decoding still uses the selected language.
Emoji recents, GIF recents and typing statistics keep their existing settings.

The spacebar says **L/A off** while paused. The pause persists across fields,
keyboard hides and restarts; the second activation removes the override and restores
the existing autocorrect/learning preferences. If autocorrect was already off, it
stays off after resuming. These saved settings are never overwritten.

Switching either way cancels pending autospace/decode and abandons the unfinished
word without correcting or learning it. Composer context and rollback pointers are
cleared so no phrase spans the pause boundary. Completed learning writes queued
before the toggle may finish; the pause is not a retroactive erase. Explicit edits
in dictionary settings remain available.

## Phone checks

1. Assign the action to an edge swipe. Type an English word, pause learning, then
   tap unfamiliar Vietnamese words and spaces. Text stays as tapped, no new entries
   or count/case changes appear in the personal dictionary, and L/A off stays visible.
2. Trigger the swipe with a word unfinished, then finish it. The toggle must not
   correct or teach that word. Try a weight slide and retype while paused too.
3. Change text fields and hide/reopen the keyboard: the pause stays enabled. Toggle
   again: the label clears and normal learning/correction returns.
4. Start with autocorrect Off, toggle twice: it remains Off. Repeat with Normal and
   Aggressive. Test the same action from a chord, shortcut row and Enter alternate.
5. Verify password/no-learning fields retain their protections after resuming.

Automated coverage includes configuration restoration at all three autocorrect
levels, shortcut round trips, and guards on dictionary mutation entrances and the
mode-change boundary. Live IME behavior requires the phone checks above.

## Validation and artifact

Full assembleDebug/test/lint gate passed. Debug and release each ran 2,240 tests,
zero failures/errors and four skips. Same signing certificate and DEV application
ID as v29; version code 140. Phone checks above remain manual.

APK: `kinetica-dev-v30-learning-toggle-arm64.apk`

SHA-256: `53c93bed4764a99e517d34615f251ebec844c67dccb795a89c36a0c5d042cb9f`
