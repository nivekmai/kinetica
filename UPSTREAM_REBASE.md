# Fork rebased onto Kinetica 3.3.0 (v36)

Upstream base `146676b`, fetched 2026-12-18. The previous main is
`5e9fd40` (local backup `backup/pre-v3.3-rebase-20261218`).
The 22 fork commits include the v35 push-to-talk changes and main release
check. The older voice and navigation commits already had rebased equivalents.

The DEV build uses version code 148 and version name `3.3.0-voice.1-dev`.
Build from main with the prepared native dependencies and run the full gate.

```
./gradlew -PvoiceLlm=true -PvoicePunctuation=true -PvoiceMoonshine=true -PvoiceHex=true assembleDebug test lint --max-workers=4
```

Manual checks after upgrading from v35

- Use the new word dropdowns to replace and recase a word, then hold the toolbar
  microphone and release. Check for one finalized transcript.
- Assign emoji and voice typing to alternate keys and verify both actions.
- Tap Space for an ordinary space, then swipe up for navigation. Select a word
  and copy it. Verify terminal backspace still works.
- Pause learning and autocorrect while typing a new word. Check the personal
  dictionary and re-enable learning. Try upstream tap calibration.
- Confirm the existing voice models, GIF recents and typing history remain.
  Attach a GIF from search and verify that the editor receives it once.

## Earlier rebases

### Kinetica 3.2.0 (v29)

Upstream base: `4d0a06e` / tag `v3.2.0`, latest release fetched 2026-12-01.
All 14 fork commits were replayed. Previous build: backup branch
`backup/pre-v3.2-rebase-20261201` (`687b89a`).

Voice dictation, optional local LLM cleanup, small punctuation model, navigation,
GIF search/recents/animated previews and typing history are preserved. Upstream
clipboard history, inline autofill and keyboard changes are retained. Clipboard
and fork panels close one another; autofill is hidden/restored around fork panels.
Explicit vertical Space swipe bindings take precedence over the default navigation
swipe, preserving upstream customization.

Version code 139, version name `3.2.0-voice-dev`, same DEV app ID and signing key.
Install over the existing app to retain its data. No upstream PR has been opened.

## Validation

Required gate, with both local voice engines enabled:

```
JAVA_HOME=/home/nivekmai/.local/share/rea/jdk-21.0.12.1+1 \
./gradlew -PvoiceLlm=true -PvoicePunctuation=true assembleDebug test lint --max-workers=4
```

ForkV3IntegrationTest covers named shortcut conversion, mutually exclusive emoji
search/fork panels, and the statistics hook's new home in CommitPath. Existing
voice, navigation, GIF handoff, preview lifecycle and history tests remain in the
combined upstream/fork suite. Native Android UI and IME focus changes require
manual device verification; JVM/source checks are not a substitute.

## Pixel Fold manual checks

1. Upgrade over v28. Confirm existing model, shortcuts, GIF recents and typing
   history remain. Open the new settings groups and switch day/night appearance.
2. Tap and swipe words, use two thumbs, select a suggestion, undo/retype and use
   backspace. Check spacing/case and field switching in a chat and browser.
3. Open emoji search, then swipe up on Space to open navigation: no emoji search
   strip remains. Close navigation and type: text goes into the editor.
4. Start local dictation via `:voice_typing`, pause/resume, then type a key: voice
   stops and normal typing resumes. Test small punctuation with LLM off, and an
   optional cleanup run. `:dictate` should still invoke the external-IME flow.
5. Swipe up on Space, enable Select, move across text, copy/paste and return to
   letters. Separately open upstream's ?123 editing page, enable Select and
   return to ABC: no crash or stuck Shift selection.
6. Search GIFs, play a preview, choose Use this GIF: one attachment goes into the
   original composer. A new field opens letters. Recents and long-press removal
   still work. Use the diagnostics dialog if an editor rejects attachment.
7. Type with the live WPM display off. Settings > Typing > Typing statistics still
   gains samples. Long idle gaps, passwords and no-learning fields must not count.


8. Open clipboard history, switch to voice/GIF/navigation, then back: only one panel
   is visible. Check password-manager autofill pills hide while a panel is open
   and return when it closes. Check an explicitly configured Space swipe still fires.

## Validated artifact

Full build/test/lint gate passed. Debug and release each ran 2,236 tests with
zero failures/errors and four skips. Lint: zero errors (63 warnings). Native
phone checks above remain manual. Signing certificate matches v28. Both local
voice engines are included; their binary/model checksums match v28.

APK: `kinetica-dev-v29-upstream-3.2.0-arm64.apk`

SHA-256: `b12356719524b44f91b6cbd43c7c33bf22941b4e111c5f9ce842232290dddb9a`
