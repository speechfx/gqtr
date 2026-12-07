# gqtr

A simple Groq-based transcription + translation CLI. Point it at a local media file; it transcribes with Groq Whisper `large-v3`, translates each segment with Groq `openai/gpt-oss-120b`, and writes JSON + TXT + XLSX (+ optional SRT).

## What it does

1. ffmpeg → 16 kHz mono FLAC; long files auto-chunk at silence.
2. Groq Whisper `large-v3` transcription (`verbose_json`, segment timestamps), multi-account key rotation over `~/speechfx/keys/groq_keys.xml`.
3. Segment-batched translation to the target language via Groq chat (`openai/gpt-oss-120b`), using the same keys.
   Skipped when the audio is already in the target language (Whisper's detected language, or `--src-lang`, compared by name or ISO code; `--force-translate` overrides).
4. Writes next to the input: `.gqtr.json` (raw), `.gqtr.txt` (timestamped), `.gqtr.xlsx`, `.gqtr.full.txt` (the whole transcript as running text, then the whole translation, no timestamps; a pause of 2 s or more starts a new paragraph; `--no-full-text` to skip); optionally `.gqtr.srt` and `.gqtr.plain.txt` (line by line, no timestamps).

## Install (Windows)

```
curl.exe -fLo gqtr.exe https://github.com/speechfx/gqtr/releases/latest/download/gqtr.exe
.\gqtr.exe install
```

Installs for the current user, no administrator rights. Needs `ffmpeg` and `ffprobe` on PATH; Java is fetched on first run if missing. Update with `gqtr update` (`--check` only looks).

## Build & run

```
mvn clean package
java -Dstdout.encoding=UTF-8 -jar gqtr/target/speechfx-gqtr-0.1.0-shaded.jar <media-file>
```

Common options: `-tr/--transcribe` (transcribe only), `-l/--to <lang>` (target language; default from settings / English), `--src-lang/--from <iso>`, `--asr-prompt-file`, `--force-translate`, `--srt`, `--plain-text`, `--no-full-text`, `--no-start-time`/`--no-end-time`/`--no-transcript` (export toggles), `--asr-model`, `--tx-model`, `-k/--keys`, `--cap-mb`, `--max-chunk-sec`, `--edit-settings`.

## Configuration

- **Keys**: `~/speechfx/keys/groq_keys.xml`, one `<groq_key account=".." enabled="y|n">gsk_..</groq_key>` per key; requests move to the next key on a rate limit. `-k` also takes a `.jsonl` file.
- **Settings**: `~/speechfx/gqtr/settings.json` (auto-created on first run), JSON:
  ```json
  { "models": { "transcription": "whisper-large-v3", "translation": "openai/gpt-oss-120b" }, "defaultLanguage": "English" }
  ```
  CLI flags override these.

## Release

Set `gqtr.version` in `gqtr/pom.xml`, commit, push, then `.\release.ps1` (`-DryRun` only builds).

## Modules

- `transcript` (`speechfx-transcript`): TXT, XLSX and SRT export.
- `groq` (`speechfx-groq`): Groq Whisper and chat client.
- `gqtr` (`speechfx-gqtr`): the command.

## Notes

- Input is local media files only.
- Whisper hallucination handling is intentionally **not** implemented yet (planned).
- Translation is best-effort per batch; if the model drops an index, that line is left untranslated rather than misaligned.
