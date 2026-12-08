# The Sound of One — Midnight Edition V4
Native offline Android player by Single S Music.

V2: cached local media index, automatic media changes, recycled song list, bounded artwork loading, home, listening history, most played, recently added, playlists, custom menus, hidden songs, duration filter and resume playback. Build via GitHub Actions; debug APK for testing, not production signing.

V3: restore paused song and queue after process death; local tag edits and cover art, export new tagged MP3 copy (not in-place), private studio notes, timestamp markers, A–B loop. Debug APK for testing only.


V4 Studio FX: independent pitch (-12 to +12 semitones) and tempo (0.5x to 2x), reverb, delay, echo, delay time, presets, and offline PCM previews. Select Audio effects from Now Playing or the overflow menu; Apply prepares the preview in the background, Reset returns to the source. Effects are temporary and scoped to the current song. Changing tracks or restarting the app clears temporary effects. Source-aligned seek positions and markers are retained. Save processed version writes a separate 16-bit PCM WAV in Music/Sound of One/Versions; it does not overwrite the original. Rendering can take time and consume temporary disk space. No extra lossy encoding is used, but extreme time-stretching/pitch shifts can introduce audible artifacts. Android decoder and device compatibility vary. Original equalizer settings are not baked into the exported WAV. Permanently delete via the track menu or Now Playing overflow with confirmation (Android system confirmation where supported). Compact Now Playing layout and fewer visible controls. Debug APK for testing only.

Test on real Android hardware: open a local song, apply pitch alone and tempo alone, apply reverb/delay/echo, seek and pause/resume, reset, save and reopen WAV, change tracks, cancel export, delete a disposable test copy and cancel a delete. Verify previous playback restoration, automatic library updates, tags, artwork, favorites and playlists.

V5: full-screen Now Playing, live Media3 PCM Studio FX with real-time sliders, presets, Midnight dialogs and video audio imports via persistent file picker grants. Export WAV separately; original videos are untouched.

V6 Aurora: custom 10-band software EQ, independent dry/wet stereo reverb with 15 room controls, shared WAV effect processing, restrained live pitch/tempo range, signal history and redesigned player. Not the FL Studio engine; existing Sonic stretch algorithm remains. Debug APK; device testing required.

V7: fixed-screen responsive player, artwork grid/list toggle, vertical EQ with coefficient-derived response, bass and treble shelves, limiter, safer delay indexing and player error recovery.

V8: individual FX and EQ resets, local named FX/EQ presets (save/open/overwrite/delete), optional visualizer default off, optional short animations respecting system animator setting, scrolling long song title.

V9: Magic Moments local segment visits; Sound Lab stereo matrix and low-frequency attenuation with WAV export (not AI stems); Sound Inspector decoded PCM metrics, approximate gated loudness and interpolated peak, sampled FFT; playback stretch recovery with alternate platform/software paths. Device verification pending.

V9.1 experimental offline AI separation: optional user-imported StemSplitio/htdemucs-onnx fp16weights model (MIT; original HT-Demucs by Meta AI Research), ONNX Runtime Android CPU, 44.1 kHz stereo four-stem WAV output with overlap crossfade. No model bundled; no audio uploaded. Requires sufficient native RAM and device validation. Model URL: https://huggingface.co/StemSplitio/htdemucs-onnx .

V9.2: removes AI stem separation and ONNX dependency; retains stereo Sound Lab, Magic Moments and Inspector. Shorter audio buffers, throttled seek preview and exact final seek, immediate individual reset and atomic FX presets, reuses DSP buffers on flush. Device latency and playback stability require testing.

V9.3: source embedded cover art prioritized over album thumbnails, per-track 384px library and up to 1536px player cache, background decoding and custom art invalidation; six local appearance palettes including Single S Fav, accessible directly in Home/header without restarting playback. Original low-resolution artwork cannot gain detail. Device validation pending.

V10: renamed Obsidian Gold without changing palette; art-derived ambience and soft edges; balanced buffer, stall recovery; offline LRC import, Sound DNA per-track FX, manual named EQ/FX headphone profiles, manual pocket lock, large car controls, PiP floating controls, ringtone WAV clipping and static-cover portrait MP4 story with original audio. Device-specific compatibility pending. No automatic lyrics lookup, sensor detection, headset auto-switch or animated story waveform.

V10.1 Chromatic Edition. User-confirmed installed baseline V10.0 (commit 07eaa93b7c00714d9db237b0413fd09fa1344185). Three coordinated color roles per theme, differentiated hero/nav/cards/studio controls, artwork ambience retained. Separate DSP paths, inactive filters skipped, neutral bypass, foreground-only PCM metering, background priority library/art/export workers, larger audio output buffers and session underrun diagnostics. More output buffering can modestly increase audible FX/seek latency; device testing required.

V10.2: recovery release restoring V10.0 DSP and buffer configuration, retaining foreground-only metering, adding bounded default-buffer retry for AudioTrack errors and copyable full failure diagnostics. New two-column Home dashboard and distinct navigation / list hierarchy; Pure Black retains black background with mint, periwinkle, peach accents. V10.1-specific DSP tests removed because experimental DSP changes were reverted. Device tests required; exact V10.1 playback error unknown.

V10.3 Signature Themes: Obsidian, Royal Gold, Crimson, Aurora, Ivory, Midnight. Existing theme slots map to new palettes (Midnight→Midnight, Obsidian Gold→Royal Gold, After Hours→Aurora, Ocean Drive→Crimson, Rose Noir→Ivory, Pure Black→Obsidian). Theme-specific shapes, fills/outlines, backgrounds, art radius/fade, navigation and native light/dark resources. Short optional UI transitions; no continuous artwork animation or fake seek animation. V10.2 audio engine unchanged. Device visual/playback validation pending.

V10.4 Welcome Edition: optional short silent launch reveal using the existing logo; skippable first-time three-step onboarding; optional local display name; time-aware Home greeting; welcome settings, replay and launch toggle. Honors reduced-motion and skips reveal when playback is already active. No audio engine changes. Sonic logo not included because original sound asset has not been supplied.

V10.5: restore V10.0-style rounded buttons, tab and navigation controls, header, mini-player, track actions and circular gradient Now Playing play button while retaining V10.4 themes, artwork ambience, dashboard, welcome and all existing features. Uses current palette and contrast-aware selected text for Ivory. Audio engine unchanged.

V10.7: restore visible EQ, FX, Queue, Notes, Save WAV, Lyrics and More labels in Now Playing Studio Suite; retain transparent backgrounds, original action handlers and 48dp touch targets. No other UI or audio changes.

V10.8: Now Playing Play/Pause glyph 36→30sp; repeat-one numeral 55% of normal repeat glyph size; Studio Suite glyphs 86% of existing size with labels unchanged. Borderless styling and touch targets retained. No playback changes.
