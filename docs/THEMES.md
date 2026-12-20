# Making a theme

A theme decides how the keyboard looks and sounds: the color, shape, texture, size and sound of every key, and what is behind them.

You can make one in the app, without this guide: open **Themes**, pick one that you like and tap **Customize**. Tap keys to choose them, or choose a whole group, and change what you want. **Export** saves the theme as a `.zip` file that you can give to anyone. They add it with **Themes → Import**.

Ikkensei has no internet permission, so it can't send a theme itself. Share the file with any app that can.

## Writing one by hand

A theme is a `.zip` with a `pack.json`. The [built-in themes](../app/src/main/assets/themes) use the same format.

```json
{
  "type": "theme",
  "name": "Candy",
  "description": "Sweet and loud",
  "background": { "color": "#FFE3EC", "color2": "#FFC9DA", "texture": "dots" },
  "keys": {
    "default": { "color": "#FFFFFF", "text": "#7A4B5C", "shape": "soft", "depth": 3, "sound": "pop" },
    "special": { "color": "#F6A5BF" },
    "row2": { "color": "#FFF3B0" },
    "enter": { "color": "#F0527F", "shape": "heart", "sound": "bell" }
  }
}
```

`type` and `name` are required. `description` is optional, up to 80 characters.

## `keys`

A style can be for many keys or just one. Everything is optional: what a style leaves out comes from the one before it in this list.

1. `default`: every key
2. `letters`: keys that type a character, and `special`: all others
3. `row2`: the characters in the second row from the top
4. `row2.1`: the first character in that row. This way a theme fits every language.
5. The key itself: the character it types (`a`, `က`, `7`), or `enter`, `space`, `backspace`, `shift`, `language`, `emoji`, `symbols`, `more_symbols`, `abc`

While ultra privacy is at work, styles for single characters are left out, because they could tell someone which key is which.

| Field | Meaning |
|---|---|
| `color` | Color of the key, as `#RRGGBB`, or `#AARRGGBB` to let the background show through |
| `color2` | Color at the bottom, for a gradient |
| `text` | Color of the label. Without it, Ikkensei picks one that can be read. |
| `border`, `border_width` | Color and width, 0 to 6 |
| `glow` | Color of the light around the key |
| `depth` | How far the key stands out, 0 to 8. It sinks in when pressed. |
| `shape` | `rounded`, `square`, `soft`, `pill`, `circle`, `cut`, `hexagon`, `diamond`, `ticket`, `cat`, `ghost`, `cloud`, `heart`, `star`, `flower` |
| `texture` | `glass`, `paper`, `wood`, `metal`, `leather`, `marble`, `carbon`, `circuit`, `stars`, `dots`, `stripes`, `checks`, `scanlines`, or a picture of your own |
| `texture_strength` | 0 to 100 |
| `font` | `normal`, `bold`, `serif`, `mono`, `handwriting` |
| `text_size` | Percent, 50 to 150 |
| `width`, `height` | Percent of the usual size, 50 to 200 and 60 to 150 |
| `sound` | `click`, `pop`, `wood`, `drum`, `bell`, `organ`, `fah`, `fart`, `fart_squeaky`, `fart_wet`, `womp` (needs Ikkensei 0.2 or newer), or a sound of your own |

Any color can be `"none"`, and so can `texture`. That takes away what a wider style added.

- Wide keys take room from the others in their row. A row is as high as its highest key.
- `circle`, `diamond`, `heart`, `star` and `flower` turn into a pill on keys that are much wider than they are high, such as the space bar.

## `background`

Takes `color`, `color2`, `texture` and `texture_strength`. The bar above the keys and the panels get colors that go with `color`, so set it to the main color of your picture if you use one. Without a color, the keyboard is light or dark like the phone.

## Your own pictures and sounds

Put the files in the zip, give each a name, and use that name in a style:

```json
"pictures": { "sky": "sky.jpg" },
"sounds": { "boing": { "file": "boing.mp3", "name": "Boing!" } },
"background": { "texture": "sky" },
"keys": { "enter": { "sound": "boing" } }
```

Pictures are cut to fill the key or the background, and saved again without hidden details such as where a photo was taken. Of sounds, the first 2 seconds are used.

## A whole sound pack

`"sound_pack": "typewriter"` or `"techno"` uses a pack from the app. To bring your own, put its folder in the zip and write the folder's name. The format is in [Making a sound pack](SOUND_PACKS.md). Keys whose style has a `sound` use that instead of the pack.

In password fields, and while ultra privacy is at work, every key makes the same click.

## Limits

1,000 styles, 64 pictures and 64 sounds, 20 MB for each file and 50 MB for the zip. Files can be in a folder inside the zip, as long as `pack.json` is in that folder too. If something is wrong with a theme, Ikkensei says what it is and adds nothing.

Only share pictures and sounds that you are allowed to share.
