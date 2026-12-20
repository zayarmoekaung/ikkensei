# Ikkensei: plan from development to Google Play

**What Ikkensei is:** a privacy-first Android keyboard. It starts with better Burmese typing, then lets you type Japanese, Chinese and (as a joke) English by spelling them out in Burmese letters, the way pinyin uses Latin letters for Chinese. The architecture leaves room for features added later.

**Principles that drive every decision**

1. **No `INTERNET` permission. Ever.** Everything runs on the device. People can check this claim on the Play listing, so it is the product's main promise. Any feature that "needs the cloud" gets a different design, or doesn't ship.
2. **Unicode Burmese first.** Ikkensei outputs standard Unicode, and can help people who still have Zawgyi text.
3. **One engine per input method.** The keyboard UI only knows about keys. `InputEngine` turns keys into text, so adding Japanese, Chinese or a new language means adding an engine and a layout, without touching the UI.
4. **Incognito by default where it matters.** Password fields and apps that set `IME_FLAG_NO_PERSONALIZED_LEARNING` get no learning and no history (`IkkenseiImeService.incognito`).

---

## Phase 0: set up your machine (½ day)

Your PC doesn't have Java or the Android SDK yet.

- [ ] Install **Android Studio** (latest stable). It bundles a JDK and installs the SDK.
- [ ] Open `C:\Users\zayar\Projects\ikkensei` in Android Studio and let it sync. Accept any suggested AGP/Kotlin/Gradle version bumps. It will also generate the Gradle wrapper JAR, which this scaffold doesn't include.
- [ ] Create an emulator (Pixel, API 36), and turn on USB debugging on a real phone.
- [ ] Run the app, follow the two steps under **Finish setting up**, and type in any text field.
- [ ] Burmese check: switch to the Burmese layout, type `မ ြ န ်` and `ေ က`. They should show as `မြန်` and `ကေ`.
- [ ] Push the repo to a **private** GitHub repo.

## Phase 1: the keyboard core (2–3 weeks)

Goal: a keyboard you can use every day in English and Burmese.

- [ ] Custom-drawn `KeyboardView` with a `Canvas` in place of the current one built from TextViews: better speed, key preview popups and long-press.
- [x] Symbols pages (`?123` and `=\<`), shared by every language, plus `,` `.` `!` `?` beside the space bar.
- [ ] Long-press for alternate characters and numbers.
- [x] Caps lock (double-tap shift).
- [x] Shift for English, and a second (shifted) Burmese page holding the less common letters (ဃ ဈ ဋ ဌ ဍ ဎ ဏ ဓ ဠ, ဣ ဤ ဥ ဦ ဧ ဩ ဪ, ၌ ၍ ၎ ၏, ္ stacking).
- [x] Backspace that repeats when held.
- [ ] Swipe on space to move the cursor.
- [x] Language key: tap 🌐 for the last-used language, hold it for the full list. New languages only need an entry in `Layouts.all`.
- [x] Settings to choose which languages appear in the picker.
- [ ] Let people reorder the languages.
- [ ] Respect the field's `inputType`: number pad, phone pad, email, URL.
- [x] Settings screen for height, vibration, sound, and light/dark/system theme. New features add their setting in `KeyboardSettings` and a row in `SettingsFragment`.
- [x] App icon and splash screen.
- [x] Key sounds: tap a key in the theme editor to give it a built-in sound or an audio file (cut to 2 seconds). It plays while the key is held. Password fields always use one plain click, because different sounds would give the password away.
- [x] Sound packs: Typewriter and Techno keyboard (playable notes and drums) built in, others imported as a `.zip`. Format: [SOUND_PACKS.md](SOUND_PACKS.md).
- [x] Emoji, stickers and memes behind the ☺ key. Stickers come from the user's pictures or from packs (`.wastickers` or a `.zip` of images); memes have their own tab. They go through Android's `commitContent`, with sharing as the way around for apps that don't take images. `node tools/make_emoji.mjs` rebuilds the emoji list for a new Unicode version.
- [x] Toolbar above the keys, which collapses to a thin handle. It also shows short messages. A new tool only needs an entry in `tools` in `IkkenseiImeService`.
- [x] Launch pad: one big and three small round buttons beside the keys, each sending an emoji, sticker, meme, phrase or recorded key presses (Enter and Delete included). Hold an emoji or image, type a phrase and tap +, or record with ●, then tap the button it should go on. Their meme sounds come from `tools/make_meme_sounds.py`. Side, colours and sounds are in settings.
- [x] Videos (0.2): the camera on the toolbar records what is played and typed, for a minute at most, and makes an MP4 of it with the keys lighting up, the text growing above them and the key sounds. Nothing is filmed or recorded with the microphone: `PerformanceRecorder` notes what happens, and `Soundtrack` and `PerformanceDrawing` play it again into a file. Never in password fields or while ultra privacy hides the keys.
- [x] Ultra privacy, in password fields only or everywhere: shuffle mode puts the character keys in random places when the keyboard opens and again after every 2 to 5 characters, and password mode shows `*` on them. Holding the eye on the toolbar shows the names. All keys then make the same click.
- [x] Language packs: a `.zip` with a keyboard, typing rules and a word list, added under Your languages. Data only, never code. Format and examples: [LANGUAGE_PACKS.md](LANGUAGE_PACKS.md). `PackEngine` types with them, on the same `ComposingEngine` as the Burmese-letter languages. `tools/make_language_packs.py` makes the examples.
- [x] Themes: look and sound of every key in one layered format, with an editor, five built-in themes (two of them made for the sound packs), import and export. Replaced the key sounds page; old choices turn into a theme. Format: [THEMES.md](THEMES.md). Everything is drawn by `KeyDrawable`; textures are made by the app, so there are no image files.
- [ ] Emoji search.
- [ ] Unit tests for every engine. Engines are plain Kotlin, so test them with a fake `InputConnection`.

## Phase 2: better Burmese typing (3–4 weeks)

This is what sets Ikkensei apart for Burmese users.

- [x] **Spelling-order typing** (`BurmeseEngine`): keys are typed the way သင်ပုန်းကြီး spells them: `ေ` always first, then the consonant, then its other signs (`ေ က ျ ာ င ် း`). The engine stores them in Unicode order.
- [x] Easier ပါဌ်ဆင့်: type it unstacked and double-tap space (`သင်ဘော` → `သင်္ဘော`, `သဒ်ဓါ` → `သဒ္ဓါ`). Only pairs allowed by Pali spelling are stacked; the `္` key handles the rest.
- [ ] **Smart fixes:** a normalizer that repairs common wrong orderings (`ု` + `ိ`, duplicated diacritics, `ဥ` vs `ဉ`, `၀` digit vs `ဝ` letter).
- [ ] **Layout design:** test 2–3 layouts with real Burmese typists (a Myanmar3-like standard and a frequency-optimized one). Let users choose.
- [ ] **Zawgyi help:** detect Zawgyi text in the field and offer one-tap conversion to Unicode. Google's `myanmar-tools` (Apache 2.0) does detection, and a converter such as Rabbit (MIT) does conversion.
- [ ] **Word suggestions, on-device:** Burmese needs syllable breaking first (rule-based; Burmese writes no spaces), then a frequency word list. Learned words live only in app-private storage, never in a backup, and the user can wipe them.

## Phase 3: alpha with friends (1–2 weeks, overlaps Phase 2)

- [ ] Use Play's **Internal testing** track (up to 100 testers, available within minutes, no review) to give friends builds.
- [ ] Add an in-app "Send feedback" that opens the user's email app with a prefilled message. No crash SDK, because crash SDKs need internet. Use **Android vitals** in Play Console instead: it reports crashes and ANRs without any code in the app.

## Phase 4: typing other languages in Burmese letters (6–10 weeks, can ship after launch)

All three are "Burmese spelling → phonetic key → candidates" engines. They share one candidate bar UI and one pipeline:

```
Burmese syllables  ──►  phonetic mapping  ──►  dictionary lookup  ──►  candidate bar
   (what you type)      (ka → か / kǎ / "ka")   (on-device data)       (tap to commit)
```

| Engine | Mapping | Dictionary (on-device) | Size / difficulty |
|---|---|---|---|
| **Burmese → English** (the joke, **done**) | Burmese syllable → English sound (`ဟယ်လို` → "hello") | 44,000 words by sound, plus the word spelled out in Latin letters | Small, easiest. It proves the pipeline. |
| **Burmese → Japanese** (**done**) | Burmese syllable → kana (`က`→か, `ကီ`→き …). Burmese and Japanese syllables line up well. | 160,000 words from Mozc's dictionary, and its costs for words that follow each other | Medium. Whole sentences become kanji. |
| **Burmese → Chinese** (**done**) | Burmese syllable → pinyin without tones (`နီဟောင်` → ni hao → 你好). | 55,000 words from Android's Pinyin keyboard (Apache 2.0), with how common they are | Medium. Many homophones, so there are up to 30 suggestions. Simplified characters only. |

- [x] **Burmese → English**, the language "ဘားဂလစ်ရှ်". `BurmeseSounds` reads the spelling aloud, `EnglishSounds` finds the words that sound closest (every difference has a price, common words get a head start), and `BurmeseEnglishEngine` shows them on the toolbar. Space, enter and punctuation take the first one. Password fields get the plain English keys instead. `tools/make_english_words.py` makes the word list; tune the prices with `EnglishSoundsTest`. Homophones (two/to/too) can only be ordered by how common they are.
- [x] **Burmese → Japanese**, the language "ဘားခနာ かな". `BurmeseKana` is a fixed chart: each syllable gives one kana, as it is written and not as it sounds (`ဟနရှိမဆု` → はなします, `ဆု` す, `စု` つ, `န်` ん, `က်` `တ်` `ပ်` っ, `း` ー, long vowels letter by letter: `တိုအု` とう). `JapaneseSounds` adds the other kana that a syllable can stand for when Japanese is spelled by ear (`တိုကျို` 東京, `မတ်စ်` ます), at a price, so the exact spelling wins. `JapaneseWords` finds the cheapest sentence through all of them. `tools/make_japanese_words.mjs` makes the dictionary; `JapaneseWordsTest` has the whole chart, and spellings by ear to tune the prices with.
- [x] **Burmese → Chinese**, the language "ဘားယင်း 拼音". `BurmesePinyin` has a spelling for each pinyin syllable, and prices for others that sound close (j and zh, -n and -ng). `ChineseWords` finds the likeliest words. `tools/make_chinese_words.mjs` makes the dictionary, and has a list of newer words and places in Myanmar; tune the prices with `ChineseWordsTest`.
- [x] Rude and sexual words are never suggested in English, Japanese or Chinese. `RUDE` in the three `tools/make_*_words` leaves them out of the lists, and `RUDE` in `JapaneseWords` and `ChineseWords` stops them from being put together from shorter words. The Play content rating relies on this.
- [ ] Chinese: use Burmese tones to choose between homophones, offer traditional characters, and learn which words follow each other.
- [ ] Japanese: let people change one word in the middle of a sentence, and remember their choices (on the device, and only if they want it).
- [ ] Let the previous word help to choose between homophones.
- [ ] Design and publish the mapping tables as a user-facing "how to type" guide. This is new; nobody has a standard for it.
- [ ] Ship dictionaries as compressed assets, or as **Play Asset Delivery** packs so the base app stays small (that's still Play, so no `INTERNET` permission is needed).
- [ ] Check the license of every dictionary before bundling, and credit them all in Settings → About → Credits (`assets/credits.txt`).
- [ ] If any engine uses native code (C/C++ for speed), build it for **16 KB page sizes**. Play requires this for apps targeting Android 15+.

## Phase 5: getting ready for release (1 week)

**Signing**
- [x] Signing set up: put `keystore.properties` (storeFile, storePassword, keyAlias, keyPassword) next to `settings.gradle.kts` and release builds are signed with that key. Without it they are unsigned.
- [x] Generate an **upload key**: `powershell -ExecutionPolicy Bypass -File tools\make-upload-key.ps1` asks for a password, makes `keys\ikkensei-upload.jks` in your user folder and writes `keystore.properties`. Back up the `.jks` and its passwords in 2 places (a password manager, plus an offline copy). `.gitignore` already blocks keystores.
- [ ] Turn on **Play App Signing** (the default for new apps). Google holds the app signing key, so losing the upload key is recoverable.

**Build**
- [ ] Release builds: R8 minify + shrink is already on. Test the **release** build on a real phone, because R8 can break things that work in debug.
- [x] To try changes on a phone that has the app from Play, build **Ikkensei Dev**: `gradle :app:assembleDev` makes `app/build/outputs/apk/dev/app-dev.apk`. It is the release build with its own ID (`com.ikkensei.keyboard.dev`), name and an orange icon, signed with this computer's debug key, so it installs beside the Play version. Never upload it.
- [ ] Bump `versionCode` on every upload and use `versionName` for people (0.1.0, 0.2.0 …).
- [x] Build an **Android App Bundle** (`.aab`) with `gradle :app:bundleRelease`; it lands in `app/build/outputs/bundle/release/`. Play no longer accepts APKs for new apps.
- [ ] `targetSdk` must meet Play's current requirement (API 36 in this scaffold; check the Play Console's "target API level" notice before each release).

**Privacy and legal**
- [x] Host the privacy policy: GitHub Pages serves `docs/` (branch `main`), so `docs/PRIVACY_POLICY.md` is at https://zayarmoekaung.github.io/ikkensei/privacy/. Change its date when it changes.
- [ ] Settle the app name: search Play and trademarks for "Ikkensei".
- [ ] Decide `applicationId` for good: `com.ikkensei.keyboard` can't change after the first upload.

## Phase 6: Play Console setup and closed testing (≥ 2 weeks, mostly waiting)

**Important for a new personal account:** Google requires a **closed test with at least 12 testers who stay opted in for 14 days in a row** before you can apply for production. Start recruiting testers in Phase 3 so this clock starts as early as possible.

- [ ] Finish account verification (identity and, if Play asks, verifying a physical Android device in the Play Console app).
- [ ] **Create app** in Play Console → app or game: App, free, and accept the declarations.
- [ ] **App content** section (all required before any review):
  - Privacy policy URL
  - **Data safety** form: answer "No data collected, no data shared". That's true only while there's no internet permission and no SDKs.
  - Ads: No
  - Content rating questionnaire (a utility should get Everyone / PEGI 3)
  - Target audience: 13+ (choosing an under-13 audience brings in the Families policy, which you don't want)
  - Government / financial / health declarations: No
- [ ] **Store listing** (text, form answers, icon, feature graphic and eight screenshots are ready in [store/LISTING.md](store/LISTING.md)):
  - App icon 512×512 PNG
  - Feature graphic 1024×500
  - At least 2 phone screenshots (show Burmese typing, the "no internet" promise, and later the Japanese/Chinese candidates)
  - Short description (80 chars), e.g. *"Private Burmese keyboard. No internet permission. Type JP/CN in Burmese letters."*
  - Full description in **English and Burmese** (add a Burmese listing translation)
  - Category: Tools (or Productivity)
- [x] Upload the `.aab` to **Closed testing**. Join link: https://play.google.com/apps/testing/com.ikkensei.keyboard
- [ ] Get 12+ testers into the [Google Group](https://groups.google.com/g/ikkensei), then send them the join link. It only works for members.
- [ ] Keep testers active: ship 2–3 updates during the 14 days and ask for feedback. Google asks about this on the production application form.

## Phase 7: production launch (1–2 weeks of review)

- [ ] After the 14 days, apply for production access (Dashboard → "Apply for production") and answer the questions about your testing.
- [ ] Once approved, promote the tested build to **Production** with a **staged rollout** (e.g. 20% → 50% → 100%) while watching Android vitals.
- [ ] Countries: Myanmar plus everywhere else (the Burmese diaspora is in Thailand, Singapore, Japan, Malaysia, the US and more).
- [ ] The first review can take several days. Keyboard apps get a closer look, so the clear privacy story helps.

## Phase 8: after launch

- [ ] Reply to reviews, especially Burmese ones. Track crash-free rate and ANRs in Android vitals.
- [ ] Release regularly: internal → closed → production, every 2–4 weeks.
- [ ] Ship Phase 4 engines one at a time (English joke → Japanese → Chinese). Each is a good "what's new" story.
- [ ] Ideas for later (each is just a new engine, layout or settings page):
  - More scripts: Shan, Mon, Karen, Pali
  - Clipboard history (local only, off in incognito)
  - People sending in their own packs for the website
  - Voice input, only if it can run on-device
- [ ] Optional: open-source the code (e.g. GPL or Apache) so people can check the privacy claim themselves.

---

## Rough timeline

| Weeks | What |
|---|---|
| 0 | Phase 0: tools, first run |
| 1–3 | Phase 1: keyboard core |
| 3–7 | Phase 2: Burmese typing. Phase 3 alpha starts around week 4 |
| 7–8 | Phase 5: release prep. Start recruiting the 12+ testers |
| 8–10 | Phase 6: closed test (14-day clock) |
| 10–12 | Phase 7: production review and staged rollout → **v1.0 live: English + Burmese** |
| 12+ | Phase 4 engines as updates: English-joke, then Japanese, then Chinese |

## Project layout

```
app/src/main/java/com/ikkensei/keyboard/
  ime/IkkenseiImeService.kt   the InputMethodService: routes keys to the active engine
  ime/KeyboardView.kt         draws keys (to be replaced by a custom-drawn view in Phase 1)
  layout/KeyboardLayout.kt    key/row/layout model, plus the English and Burmese layouts
  layout/LanguageSwitcher.kt  current and previous language, behind the 🌐 key
  engine/InputEngine.kt       engine interface + EngineRegistry (add new engines here)
  engine/DirectEngine.kt      commits keys as typed (English, symbols)
  engine/BurmeseEngine.kt     Burmese in spelling order → Unicode order
  engine/ComposingEngine.kt   base of the engines that underline a word while it is typed, and suggest what it can mean
  theme/Theme.kt              styles for groups of keys and single keys, and how they add up
  theme/Themes.kt             built-in and own themes, import and export
  theme/KeyShape.kt, Textures.kt  outlines and patterns
  ime/KeyDrawable.kt          draws a key, its glow, side, texture and border
  settings/ThemeEditorPage.kt changes a theme
  language/LanguagePack.kt    reads the pack.json of a language the user added
  language/LanguagePacks.kt   adds, finds and removes them
  language/PackEngine.kt      types with the rules and words of a pack
  pack/PackArchive.kt         reads sound and language packs safely from a zip
  engine/BurmeseEnglishEngine.kt  English words spelled by sound
  engine/BurmeseJapaneseEngine.kt  Japanese sentences spelled by sound
  engine/BurmeseSpelling.kt   splits Burmese spelling into syllables
  engine/BurmeseKana.kt       the chart from Burmese syllables to kana
  engine/JapaneseSounds.kt    other kana it can stand for when spelled by ear
  engine/JapaneseWords.kt     turns kana into sentences with kanji
  engine/BurmeseChineseEngine.kt  Chinese sentences spelled by sound
  engine/BurmesePinyin.kt     the pinyin that a Burmese spelling can stand for
  engine/ChineseWords.kt      turns pinyin into Chinese words
  engine/BurmeseSounds.kt     how a Burmese spelling sounds, and the same in Latin letters
  engine/EnglishSounds.kt     finds the English words that sound closest
  engine/TextBuffer.kt        lets one engine type into another
  ime/KeyboardStyle.kt        light/dark colours, key height and vibration
  sound/KeySounds.kt          plays a key's sound while it is held
  sound/KeyVoices.kt          finds which sound a key has, for playing and for videos
  sound/SoundLibrary.kt       built-in sounds and the ones the user added
  sound/SoundPack.kt          reads a pack's pack.json and finds the sound for a key
  sound/SoundPacks.kt         built-in and imported packs
  ime/KeyboardFrame.kt        puts the toolbar, the keys and the launch pad together
  ime/KeyboardToolbar.kt      the collapsible bar above the keys, and its messages
  ime/LaunchPadView.kt        draws the launch pad, in the keyboard and in settings
  ime/MechButton.kt           one launch pad button, drawn as a push button that sinks in
  launchpad/KeyRecording.kt   records key presses and plays them back through the engines
  performance/Performance.kt  notes key presses, text and sounds while a video is recorded
  performance/Playback.kt     what can be seen at each moment of it
  performance/Soundtrack.kt   mixes its sounds again, without a microphone
  performance/PerformanceDrawing.kt  draws the pictures, with ime/KeyboardPicture.kt for the keys
  performance/VideoWriter.kt  turns pictures and sound into an MP4
  performance/PerformanceActivity.kt  shows the video, to send or delete
  launchpad/LaunchPad.kt      what each launch pad button sends, looks and sounds like
  ime/MediaPanel.kt           the emoji, sticker and meme tabs that replace the keys
  engine/EmojiClusters.kt     lets backspace delete a whole emoji
  media/EmojiList.kt          every emoji, and the ones used recently
  media/MediaLibrary.kt       the user's stickers, packs and memes
  media/ImageImporter.kt      shrinks pictures and removes their hidden details
  media/ImageSender.kt        hands an image to the app being typed in
  media/MediaGrid.kt          the scrolling grid, shared by the keyboard and the settings page
  settings/CollectionPage.kt  add and remove stickers and memes
  settings/LaunchPadPage.kt   the launch pad's side, phrases, colours and sounds
  settings/SoundPickingPage.kt  choosing, adding and removing sounds, shared by the next page and the one above
  settings/PickerSheet.kt     slide-up panel with tiles for picking sounds and packs
  settings/KeyboardSettings.kt  every setting, stored on the device
  settings/SettingsFragment.kt  settings pages, including first-run setup
  settings/SettingsActivity.kt  hosts the pages, the splash screen and the try-it field
app/src/main/res/xml/method.xml   IME declaration (languages are picked inside Ikkensei)
docs/PRIVACY_POLICY.md            privacy policy, served by GitHub Pages
```
