# Making a sound pack

A sound pack is a `.zip` file with a `pack.json` and some audio files. Import it in Ikkensei under **Themes → Customize → Sound → Sound pack → Import**. A [theme](THEMES.md) can also bring its sound pack along.

The two built-in packs use the same format. To start from one, zip a folder from [`app/src/main/assets/sound_packs`](../app/src/main/assets/sound_packs). Sad Violin, for moments that deserve no respect, is in [`docs/sound_packs`](../docs/sound_packs).

## Example

```json
{
  "name": "My pack",
  "description": "Soft taps and two notes",
  "sounds": {
    "tap":  { "file": "tap.wav" },
    "ding": { "file": "ding.mp3" },
    "note": { "file": "note.wav", "play": "hold" }
  },
  "keys": {
    "default": "tap",
    "enter": "ding",
    "row2.1": { "sound": "note", "semitones": 0, "label": "C" },
    "row2.2": { "sound": "note", "semitones": 2, "label": "D" }
  }
}
```

`name` is required. `description` is optional, up to 80 characters, and is shown under the name.

## `sounds`

| Field | Meaning |
|---|---|
| `file` | The audio file in the zip. WAV, MP3, OGG, M4A and anything else the phone can play. |
| `play` | `once` (the default) plays to the end, even after a quick tap. `hold` repeats while the key is held and stops when it is released. |

- Only the first **2 seconds** of a file are used.
- For `once`, silence at the start is skipped.
- `hold` sounds are used exactly as they are, so make the end flow into the start. Use WAV for these: MP3 adds a little silence, which is heard as a gap.

## `keys`

Each key gets the name of a sound, or an object:

| Field | Meaning |
|---|---|
| `sound` | The name of the sound |
| `semitones` | Plays it higher or lower, from -12 to 12. One recording can make a whole scale. |
| `label` | Up to 4 characters, shown small on the key |

A key can be named in three ways. If several match, the first in this list wins:

1. **By what it is:** the character it types (`a`, `က`, `7`), or `enter`, `space`, `backspace`, `shift`, `language`, `emoji`, `symbols`, `more_symbols`, `letters`.
2. **By where it is:** `row2.1` is the first key in the second row from the top. Only keys that type a character are counted. This way a pack works in every language.
3. **`default`:** every other key.

Keys that match nothing keep the standard click.

## Limits

64 sounds, 20 MB for each file and 50 MB for the zip. Files can be in a folder inside the zip, as long as `pack.json` is in that folder too.
