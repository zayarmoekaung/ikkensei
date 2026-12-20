// Everything the main pages say, in three languages. Guides, the workshop and the privacy policy are in English.
// Klingon only has the important parts, with what they mean in `gloss`. The rest falls back to English.

export const LANGS = { en: 'English', my: 'မြန်မာ', tlh: 'tlhIngan Hol' };

const en = {
  title: 'Ikkensei: one good keyboard, four bad ideas',
  description: 'A Burmese keyboard for Android with no internet permission. It also types Japanese, Chinese, English and Korean in Burmese letters, and plays techno. Someone asked for the opposite.',
  skip: 'Skip to content',
  nav: { home: 'Home', about: 'Why?', packs: 'Packs', make: 'Make your own', privacy: 'Privacy' },
  tester: 'Become a tester',
  hero: {
    h1: ['One good keyboard.', 'Four bad ideas.', 'One techno jam.'],
    lead: 'Ikkensei is a proper Burmese keyboard for Android that can’t go online. It also types Japanese, Chinese, English and Korean in Burmese letters, because someone asked for the opposite. And the keys are a synth and a drum kit, so you can drop Beethoven instead of replying.',
    soon: 'Android 7 or newer. Only testers can get it on Google Play for now.',
    empty: 'Tap the keys. Sound on.',
    try: 'Try it now',
    playing: 'Look, no hands.',
    yourTurn: 'Your turn. Tap the keys.',
    again: 'Play again',
    stop: 'Stop',
    close: 'Close',
    themes: 'Change the theme',
    sound: 'Sound',
  },
  ideas: {
    h2: 'The four bad ideas',
    lead: 'You know what it sounds like, and you know Burmese letters. That’s enough. Tap a word and watch.',
    items: {
      burkana: ['Japanese, spelled by ear.', 'Whole sentences turn into kanji.'],
      buryin: ['Pinyin for people who never learned pinyin.', 'Forget the tones. We did.'],
      burglish: ['English, in Burmese letters.', 'Slower than typing English. That’s the point.'],
      burrean: ['Everything you learned from dramas.', 'A small language pack to add yourself.'],
    },
    note: 'These words are prepared, because the dictionaries live in the app. There it works for whole sentences.',
  },
  good: {
    h2: 'The good keyboard',
    lead: 'The Burmese part is not a joke.',
    items: [
      ['Type it as you spell it', 'In သင်ပုန်းကြီး order: ေ first, then the letter, then its signs. It’s saved as standard Unicode, so it reads right everywhere.', ['ေ', 'က', 'ျ', 'ာ', 'င', '်', 'း'], 'ကျောင်း'],
      ['Stacked letters, without the hunt', 'Write the word flat, then tap space twice. Ikkensei knows which letters go on top of each other.', ['သင်ဘော', '␣', '␣'], 'သင်္ဘော'],
      ['Shift has the rest', 'The less common letters are one tap away, and every language has its symbols.', ['⇧', 'အ'], 'ဤ'],
    ],
  },
  quiet: {
    h2: 'It can’t tell anyone',
    lead: 'Ikkensei has no internet permission. Not “we promise not to”: Android won’t let it. No ads, no analytics, no account.',
    nearby: 'It also helps against people looking over your shoulder. Try both:',
    shuffle: 'Shuffle mode',
    shuffleText: 'Moves the keys around every few taps.',
    password: 'Password mode',
    passwordText: 'Hides what is on them.',
    link: 'Read the privacy policy',
  },
  yours: {
    h2: 'Every key can be a cat',
    lead: 'Change the color, shape, texture, size and sound of any key. Save it as a file and hand it to a friend.',
    all: 'See all packs',
    make: 'Make your own',
  },
  extras: {
    h2: 'Also in there',
    items: [
      ['Launch pad', 'Big buttons beside the keys for an emoji, a phrase or recorded key presses. Out of the box, the big one says FAH.'],
      ['Stickers and memes', 'Import packs or add your own pictures. Memes have their own tab, as they should.'],
      ['A techno keyboard', 'The keys are a real piano and drum kit. You can play songs while you ignore your messages.'],
      ['More languages', 'Add one with a small file, or make it yourself.'],
    ],
  },
  end: {
    h2: 'Help it out of the lab',
    lead: 'Google wants at least 12 people to test the keyboard for two weeks before it can be on Play. You could be one of them. All you need is an Android phone.',
    steps: [
      ['Join the Google Group', 'Sign in with the Google account you use on your phone. Google only lets group members in.'],
      ['Get it on Google Play', 'Tap “Become a tester” there, then install it. Please keep it for two weeks.'],
    ],
  },
  about: {
    title: 'Why does this exist?',
    description: 'How a respectful disagreement about typing became a keyboard.',
    h1: 'Built with respect. And some spite.',
    story: [
      'It started on LinkedIn, with a senior in our industry whom we look up to. They had an idea: typing Burmese with the English alphabet.',
      'We read it, and we respect it, kinda. Then we closed the tab and built the exact opposite.',
      'First came English in Burmese letters, purely to make a point. The point was made. But the keyboard was right there, and Japanese has sounds too.',
    ],
    tallyTitle: 'It got out of hand',
    tally: [
      ['Burglish', 'ဘားဂလစ်ရှ်', 'English in Burmese letters. The original offence.'],
      ['Burkana', 'ဘားခနာ', 'Japanese. It writes real kanji, which nobody expected, us included.'],
      ['Buryin', 'ဘားယင်း', 'Chinese, because we had already gone too far to stop.'],
      ['Bur-rean', 'ဘားရီးယန်း', 'Korean. By now anyone could add a language, so someone had to.'],
    ],
    seriousTitle: 'The part that isn’t a joke',
    serious: [
      'A keyboard sees everything you write: your messages, your searches, your passwords. So this one can’t go online at all. You don’t have to trust us on that. Look at its permissions.',
      'And Burmese deserves a keyboard that follows how we learned to spell. That’s the part we’re proud of.',
    ],
    thanksTitle: 'To our senior',
    thanks: 'Thank you for the idea. We mean it. We even made you a theme.',
    thanksLink: 'Senior Approved',
    who: ['Made by', 'in Myanmar letters, mostly.'],
  },
  packs: {
    title: 'Packs',
    description: 'Themes, sound packs and language packs for Ikkensei, free to download.',
    h1: 'Packs',
    lead: 'Download a file, then import it in Ikkensei. A pack only holds data. It can’t run code or read what you type.',
    themes: 'Themes', themesHow: 'In the app: Themes → Import',
    sounds: 'Sound packs', soundsHow: 'In the app: Themes → Customize → Sound → Sound pack → Import',
    languages: 'Language packs', languagesHow: 'In the app: Your languages → Add a language',
    inApp: 'Already in the app',
    tryIt: 'Wear it', wearing: 'Wearing it', listen: 'Listen', download: 'Download',
    yours: 'Nothing here you like?',
    yoursLink: 'Make your own',
    languageNote: 'The word lists in these are short. They are a start to build on.',
    languageText: {
      'korean-in-burmese': 'Korean in Burmese letters. The fourth bad idea.',
      klingon: 'Klingon in Burmese letters. We said four bad ideas. We lied.',
      romaji: 'Japanese in Latin letters, for the traditionalists.',
      thai: 'Thai with its usual Kedmanee keys.',
    },
    themeText: {},
    soundText: {},
  },
  make: {
    title: 'Make your own',
    description: 'Let your AI agent make a theme, sound pack or language pack for Ikkensei, or read the guides and make it by hand.',
    h1: 'Make your own',
    lead: 'A pack is a small text file in a zip, sometimes with sounds, pictures or words. You can write one by hand. Or you can make a robot do it.',
    agentTitle: 'Let your agent do it',
    steps: [
      ['Copy the kit', 'It has the whole format, an example and a list of things to check.'],
      ['Paste it into your agent', 'ChatGPT, Claude, Gemini, whichever you like. Then say what you want.'],
      ['Check it in the workshop', 'See it, hear it, and get a zip that the app can import.'],
    ],
    kinds: {
      theme: ['A theme', 'Looks and sounds of every key', 'Make me a theme like a rainy night market in Yangon'],
      sound: ['A sound pack', 'What typing sounds like', 'Make me a sound pack of tiny glass bells'],
      language: ['A language pack', 'New keys, rules or words', 'Make me a language pack for Spanish in Burmese letters'],
    },
    say: 'Then say:',
    copy: 'Copy for your agent', copied: 'Copied', read: 'Read what it says', guide: 'Guide for humans',
    workshopTitle: 'The workshop',
    workshop: 'Paste what your agent wrote, or drop in your files. The workshop finds mistakes, shows the keyboard and makes the zip. It all happens in your browser, and nothing is uploaded.',
    workshopLink: 'Open the workshop',
  },
  footer: { made: 'Made with respect and some spite by', credits: 'Credits', source: 'Source', guides: 'Guides' },
};

// Not a translation: it is in the voice of the person who made the keyboard. Running sentences with a shrug at the end,
// ကျတော် and လဲ, English words where they punch harder. No ပါသည်, no bookish words, no rows of short slogans.
const my = {
  title: 'Ikkensei: မြန်မာစာက အတည်၊ ကျန်တာ ပေါက်ကရ',
  description: 'အင်တာနက် permission လုံးဝမပါတဲ့ Android မြန်မာကီးဘုတ်။ ဂျပန်၊ တရုတ်၊ English၊ ကိုရီးယားစာတွေပါ မြန်မာလိုပေါင်းပြီး ရိုက်လို့ရသလို ပျင်းရင် techno ဝင်တီးလို့လဲ ရသေးတယ်။',
  skip: 'စာဆီ တန်းသွားမယ်',
  nav: { home: 'Home', about: 'ဘာလို့လဲ', packs: 'Packs', make: 'ကိုယ်တိုင်လုပ်', privacy: 'Privacy' },
  tester: 'Tester ဝင်လုပ်မယ်',
  hero: {
    h1: ['မြန်မာစာက အတည်။', 'ကျန်တာ ပေါက်ကရ။', 'ပျင်းရင် ကောက်တီး။'],
    lead: 'အင်တာနက် လုံးဝမသုံးတဲ့ မြန်မာကီးဘုတ်ပေါ့။ မထူးဘူးဆိုပြီး ဂျပန်၊ တရုတ်၊ English၊ ကိုရီးယားစာတွေပါ မြန်မာလိုပေါင်းပြီး ရိုက်လို့ရအောင် လုပ်ထားတာ။ ကီးတွေကလဲ synth နဲ့ drum kit ဖြစ်နေတော့ စာမပြန်ချင်တဲ့အချိန် techno ဝင်တီးနေလို့ရတယ်။',
    soon: 'Android 7 ကစပြီး ရတယ်။ Play Store မှာ tester တွေပဲ အရင်ဒေါင်းလို့ရသေးတယ်။',
    empty: 'ကီးတွေ နှိပ်ကြည့်လေ၊ အသံတော့ ဖွင့်ထားဦး။',
    try: 'တီးပြစမ်း',
    playing: 'Look, no hands!',
    yourTurn: 'ကဲ မင်းအလှည့်၊ တီးကြည့်လိုက်တော့။',
    again: 'Play again',
    stop: 'Stop',
    close: 'Close',
    themes: 'Theme ပြောင်းမယ်',
    sound: 'Sound',
  },
  ideas: {
    h2: 'ပေါက်ကရ လေးခု',
    lead: 'ဘယ်လိုအသံထွက်လဲ သိရင်ရပြီ၊ ကြားတဲ့အတိုင်း မြန်မာလို ပေါင်းချလိုက်ရုံပဲ။ အောက်က စာလုံးတခုခု နှိပ်ကြည့်လိုက်။',
    items: {
      burkana: ['Anime ကြည့်ပြီး နားထဲရှိသမျှ ပေါင်းချလိုက်ရင် ဂျပန်စာ ဖြစ်ရော။', 'တကြောင်းလုံးရိုက်လဲ kanji ပြောင်းပေးသေးတယ်။'],
      buryin: ['Pinyin တခါမှ မသင်ဖူးပေမယ့် တရုတ်စာတော့ ရိုက်ချင်တဲ့သူတွေအတွက်။', 'Tone တွေကတော့ ကျတော်လဲ မသိတော့ ထည့်မထားဘူး။'],
      burglish: ['English စာကို မြန်မာလို ပေါင်းတာ။', 'ရိုးရိုးရိုက်တာထက် ပိုနှေးတာတော့ သိတယ်၊ ရွဲ့ချင်လို့ လုပ်ထားတာကိုး။'],
      burrean: ['K-drama တွေကြည့်ပြီး ရထားသမျှ ဒီမှာလာသုံးလို့ရတယ်။', 'Language pack သေးသေးလေး တခုတော့ သွင်းရမယ်။'],
    },
    note: 'ဒီမှာက demo ဆိုတော့ စာလုံးနည်းနည်းပဲ ပါတာ။ Dictionary အကြီးကြီးတွေက app ထဲမှာဆိုတော့ အဲ့ဒီမှာကျ တကြောင်းလုံး ရိုက်လို့ရတယ်။',
  },
  good: {
    h2: 'အတည်လုပ်ထားတဲ့အပိုင်း',
    lead: 'မြန်မာစာကိုတော့ နောက်မထားဘူး ဟ။',
    items: [
      ['ပေါင်းတဲ့အတိုင်း ရိုက်ရုံပဲ', 'ငယ်ငယ်က သင်ပုန်းကြီးမှာ သင်ခဲ့ရတဲ့အတိုင်း သဝေထိုးအရင်ရိုက် ပြီးမှ ဗျည်း ပြီးမှ ကျန်တာတွေ လိုက်ရိုက်သွားရုံပဲ။ Unicode အစစ်နဲ့ သိမ်းပေးတော့ ဘယ်သူ့ဆီပို့ပို့ လေးထောင့်ကွက်တွေ ဖြစ်မသွားဘူး။', ['ေ', 'က', 'ျ', 'ာ', 'င', '်', 'း'], 'ကျောင်း'],
      ['ပါဌ်ဆင့် လိုက်ရှာမနေနဲ့တော့', 'ရိုးရိုးရိုက်ပြီး space နှစ်ချက်ခေါက်လိုက်ရင် ဘယ်ဟာဆင့်ရမလဲ သူ့ဘာသာသူ သိတယ်။', ['သင်ဘော', '␣', '␣'], 'သင်္ဘော'],
      ['ကျန်တာတွေ Shift ထဲမှာ', 'သိပ်မသုံးဖြစ်တဲ့ စာလုံးတွေ Shift အောက် ထိုးထည့်ထားတယ်၊ symbol တွေလဲ အစုံပဲ။', ['⇧', 'အ'], 'ဤ'],
    ],
  },
  quiet: {
    h2: 'သိလဲ ပြန်မတိုင်တတ်ဘူး',
    lead: 'Ikkensei မှာ internet permission ကို မပါတာ။ “မပို့ပါဘူး” လို့ ကတိပေးနေတာမျိုးမဟုတ်ဘဲ ပို့ချင်ရင်တောင် Android က ပေးမပို့တာ။ Ads တွေ analytics တွေလဲ မပါဘူး၊ account လဲ ဖွင့်စရာမလိုဘူး။',
    nearby: 'Line ကားပေါ်မှာ ဘေးကနေ ခိုးဖတ်တတ်တဲ့သူတွေအတွက်လဲ ထည့်ပေးထားတယ်၊ နှိပ်ကြည့်လိုက် -',
    shuffle: 'Shuffle mode',
    shuffleText: 'နည်းနည်းရိုက်လိုက်တိုင်း ကီးတွေ နေရာလျှောက်ပြောင်းနေတာ။',
    password: 'Password mode',
    passwordText: 'ကီးပေါ်က စာတွေ ဖျောက်ထားတာ။',
    link: 'Privacy policy ဖတ်မယ်',
  },
  yours: {
    h2: 'ကီးတိုင်း ကြောင်ဖြစ်ချင်လဲ ရတယ်',
    lead: 'အရောင်ရော shape ရော texture ရော size ရော အသံပါ ကီးတခုချင်းစီ ကြိုက်သလို လျှောက်ပြင်လို့ရတယ်။ ပြီးရင် file ထုတ်ပြီး သူငယ်ချင်းတွေကို ပို့လိုက်ပေါ့။',
    all: 'Pack တွေ အကုန်ကြည့်မယ်',
    make: 'ကိုယ်တိုင်လုပ်မယ်',
  },
  extras: {
    h2: 'တခြားဟာတွေလဲ ပါသေးတယ်',
    items: [
      ['Launch pad', 'ကီးတွေဘေးမှာ ခလုတ်အကြီးကြီးတွေ ထည့်ထားတာ။ Emoji တို့ စာတို့ ထည့်ထားလို့ရသလို နှိပ်ထားတာတွေကို record လုပ်ပြီး ပြန်ဖွင့်လို့လဲ ရတယ်။ အကြီးဆုံးတခုကတော့ နှိပ်လိုက်ရင် FAH လို့ အော်တာပဲ။'],
      ['Sticker နဲ့ meme', 'Pack သွင်းလဲရ ကိုယ့်ပုံတွေထည့်လဲရတယ်။ Meme တွေကတော့ အရေးကြီးတော့ tab သပ်သပ် ပေးထားတာပေါ့။'],
      ['Techno ကီးဘုတ်', 'ကီးတွေက piano နဲ့ drum kit တကယ်ဖြစ်နေတော့ seen ပြထားပြီး သီချင်းထိုင်တီးနေလို့ရတယ်။'],
      ['Language တွေ ထပ်ထည့်', 'File သေးသေးလေးတခု သွင်းလိုက်ရင်ရပြီ၊ မရှိသေးရင် ကိုယ်တိုင်လုပ်လိုက်ပေါ့။'],
    ],
  },
  end: {
    h2: 'Tester လိုနေတယ် ဟ',
    lead: 'Google က Play Store ပေါ်တင်ချင်ရင် လူ ၁၂ ယောက်လောက်နဲ့ နှစ်ပတ် test ခိုင်းထားတော့ လူလိုက်ရှာနေရတာပဲ။ Android ဖုန်းရှိရင် လာကူဦး။',
    steps: [
      ['Google Group ထဲ ဝင်', 'ဖုန်းမှာသုံးတဲ့ Google account နဲ့ ဝင်နော်၊ group ထဲမရှိရင် Google က ပေးမဒေါင်းဘူး။'],
      ['Google Play မှာ ဒေါင်း', '“Become a tester” နှိပ်ပြီး install လုပ်လိုက်ရုံပဲ။ နှစ်ပတ်လောက်တော့ မဖြုတ်လိုက်နဲ့ဦး။'],
    ],
  },
  about: {
    title: 'ဘာလို့ လုပ်ဖြစ်သွားတာလဲ',
    description: 'LinkedIn ပေါ်က idea တခုကို ရွဲ့ရင်းနဲ့ ကီးဘုတ်တခု ဖြစ်သွားတဲ့အကြောင်း။',
    h1: 'လေးစားပါတယ်၊ ဒါပေမယ့် နည်းနည်းတော့ ရွဲ့ချင်တယ်။',
    story: [
      'LinkedIn ပေါ်မှာ ကျတော်လေးစားရတဲ့ စီနီယာတယောက်က မြန်မာစာကို English alphabet နဲ့ ရိုက်ချင်တယ်ဆိုတဲ့ idea လေး ပြောတာကနေ စတာ။',
      'ကျတော်လဲ ဖတ်ပြီး အဲ့တာဆို ပြောင်းပြန်လုပ်ကြည့်ရင်ရော ဘယ်လိုနေမလဲဆိုပြီး တကယ်ထိုင်လုပ်လိုက်တာပဲ။',
      'အစကတော့ English စာကို မြန်မာလိုပေါင်းတာလေးနဲ့ ရွဲ့ပြီး ရပ်မလို့ပဲ။ ဒါပေမယ့် ကီးဘုတ်ကလဲ ရှိနေပြီ ဂျပန်စာကလဲ အသံထွက်နဲ့ပဲဆိုတော့ မထူးဘူးဆိုပြီး ဆက်လုပ်ဖြစ်သွားတာ။',
    ],
    tallyTitle: 'နည်းနည်း လက်လွန်သွားတယ်ထင်တယ်',
    tally: [
      ['Burglish', 'ဘားဂလစ်ရှ်', 'English စာ။ အကုန်လုံး ဒီကောင်က စတာပဲ။'],
      ['Burkana', 'ဘားခနာ', 'ဂျပန်စာ။ လျှောက်လုပ်ကြည့်တာ kanji အစစ်တွေ ထွက်လာတော့ ကျတော်တောင် လန့်သွားတယ်။'],
      ['Buryin', 'ဘားယင်း', 'တရုတ်စာ။ ဒီလောက်တောင် ရောက်နေမှတော့ ရပ်လဲ မထူးတော့ဘူးဆိုပြီး ဆက်လုပ်လိုက်တာ။'],
      ['Bur-rean', 'ဘားရီးယန်း', 'ကိုရီးယားစာ။ Language pack ထည့်လို့ရအောင် လုပ်ပြီးသွားတော့ တခုလောက်တော့ စမ်းရမှာပေါ့။'],
    ],
    seriousTitle: 'ဒါကတော့ အတည်ပြောတာ',
    serious: [
      'ကီးဘုတ်ဆိုတာ ကိုယ်ရိုက်သမျှ အကုန်မြင်နေရတာ။ Chat တွေရော search တွေရော password တွေပါ မကျန်ဘူး။ အဲ့တာကြောင့် internet permission ကို လုံးဝ မထည့်ထားတာ။ ကျတော်ပြောတာ ယုံစရာမလိုဘူး၊ app ရဲ့ permission တွေ ဝင်ကြည့်လိုက်ရင် သိတယ်။',
      'နောက်တခုက မြန်မာစာကို ငယ်ငယ်က သင်ခဲ့ရတဲ့အတိုင်း ပေါင်းပြီး ရိုက်လို့ရစေချင်တာ။ ကျန်တာတွေ ပေါက်ကရဖြစ်နေပေမယ့် ဒီအပိုင်းကိုတော့ ကျတော် တကယ်ကျေနပ်တယ်။',
    ],
    thanksTitle: 'စီနီယာကြီးသို့',
    thanks: 'Idea အတွက် တကယ် ကျေးဇူးတင်ပါတယ်။ အားနာလို့ theme တခုတောင် လုပ်ပေးထားသေးတယ်။',
    thanksLink: 'Senior Approved',
    who: ['လုပ်တဲ့သူ', ''],
  },
  packs: {
    title: 'Packs',
    description: 'Ikkensei အတွက် theme တွေ sound pack တွေ language pack တွေ အလကားဒေါင်းလို့ရတယ်။',
    h1: 'Packs',
    lead: 'ကြိုက်တာဒေါင်းပြီး Ikkensei ထဲ import လုပ်လိုက်ရုံပဲ။ Pack ထဲမှာ code မပါတော့ ရိုက်ထားတာတွေ ခိုးဖတ်မှာ ပူစရာမလိုဘူး။',
    themes: 'Themes', themesHow: 'App ထဲမှာ: Themes → Import',
    sounds: 'Sound packs', soundsHow: 'App ထဲမှာ: Themes → Customize → Sound → Sound pack → Import',
    languages: 'Language packs', languagesHow: 'App ထဲမှာ: Your languages → Add a language',
    inApp: 'App ထဲ ပါပြီးသား',
    tryIt: 'ဝတ်ကြည့်မယ်', wearing: 'ဝတ်ထားတယ်', listen: 'နားထောင်မယ်', download: 'Download',
    yours: 'ကြိုက်တာ မတွေ့ဘူးလား',
    yoursLink: 'ကိုယ်တိုင်လုပ်လိုက်လေ',
    languageNote: 'စာလုံးတွေကတော့ သိပ်မများသေးဘူး၊ ကိုယ့်ဘာသာ ဆက်ဖြည့်သွားလို့ရအောင် အစလုပ်ပေးထားတာ။',
    languageText: {
      'korean-in-burmese': 'ကိုရီးယားစာကို မြန်မာလိုပေါင်းတာ။ နံပါတ်လေး ပေါက်ကရပေါ့။',
      klingon: 'Klingon စာကို မြန်မာလိုပေါင်းတာ။ ပေါက်ကရ လေးခုလို့ ပြောထားပေမယ့် မထူးဘူးဆိုပြီး နံပါတ်ငါးပါ ထည့်လိုက်တာပဲ။',
      romaji: 'ဂျပန်စာကို English alphabet နဲ့ပဲ ရိုးရိုးတန်းတန်း ရိုက်ချင်တဲ့သူတွေအတွက်။',
      thai: 'ထိုင်းစာ။ ထိုင်းတွေ သုံးနေကျ Kedmanee layout အတိုင်းပဲ။',
    },
    themeText: {
      neko: 'ကီးတိုင်းက ကြောင်၊ Enter ကတော့ အသည်းပုံ', typewriter: 'လက်နှိပ်စက်အိုကြီး၊ Enter ခေါက်လိုက်ရင် ဒင်ခနဲမြည်တယ်', techno: 'Neon မီးတွေနဲ့ piano နဲ့ drum kit၊ တီးသာတီး',
      galaxy: 'အာကာသထဲ မျောနေတဲ့ ဖန်ကီးလေးတွေ', ikkensei: 'ရိုးရိုးလေးပဲ၊ light ရော dark ရော ရတယ်', thingyan: 'ပိတောက်ပန်းတွေနဲ့ ရေတွေ အများကြီးပဲ',
      teashop: 'ချိုဆိမ့်တခွက်သောက်ရင်း စာရိုက်လို့ရအောင်', honour: 'Klingon တွေအတွက်၊ ဒီနေ့ စာရိုက်ဖို့ ကောင်းတဲ့နေ့ပဲ', senior: 'ဝါကြန့်ကြန့်နဲ့ သပ်သပ်ရပ်ရပ်၊ စီနီယာကြီး စိတ်ကျေနပ်အောင်',
    },
    soundText: { typewriter: 'တဂျောက်ဂျောက်နဲ့ Enter ခေါက်ရင် ဒင်ခနဲ', techno: 'Synth နဲ့ drum၊ သီချင်းတီးလို့ရတယ်', fartsichord: 'အီးသံနဲ့ classical ကို နှစ် octave တိတိ တီးလို့ရအောင် လုပ်ထားတာ၊ မတောင်းပန်ဘူး', 'sad-violin': 'သူများ ညည်းနေရင် ဘေးကနေ တယောလေး ထိုးပေးဖို့၊ Enter ခေါက်ရင် womp womp' },
  },
  make: {
    title: 'ကိုယ်တိုင်လုပ်',
    description: 'Ikkensei အတွက် theme တို့ sound pack တို့ language pack တို့ကို AI agent ခိုင်းပြီးဖြစ်ဖြစ် guide ဖတ်ပြီးဖြစ်ဖြစ် ကိုယ်တိုင်လုပ်လို့ရတယ်။',
    h1: 'ကိုယ်တိုင်လုပ်',
    lead: 'Pack ဆိုတာ zip ထဲက text file လေးတခုပါပဲ၊ တချို့ကျ အသံတွေ ပုံတွေ ပါတာပေါ့။ ကိုယ်တိုင်ထိုင်ရေးလို့ရပေမယ့် ပျင်းရင်တော့ AI ခိုင်းလိုက်ပေါ့။',
    agentTitle: 'Agent ကို ခိုင်းလိုက်',
    steps: [
      ['Kit ကို copy ကူး', 'Format ရော example ရော စစ်ရမယ့် checklist ရော အကုန်ထည့်ပေးထားတယ်။'],
      ['Agent ထဲ paste ချ', 'ChatGPT ဖြစ်ဖြစ် Claude ဖြစ်ဖြစ် Gemini ဖြစ်ဖြစ် ရတယ်၊ ပြီးရင် ကိုယ်လိုချင်တာ ပြောလိုက်ရုံပဲ။'],
      ['Workshop မှာ စစ်', 'ရုပ်ရော အသံရော စမ်းကြည့်ပြီး အဆင်ပြေရင် zip ယူပြီး app ထဲ import လုပ်လိုက်။'],
    ],
    kinds: {
      theme: ['Theme', 'ကီးတွေရဲ့ ရုပ်နဲ့ အသံ', 'မိုးရွာနေတဲ့ ရန်ကုန်ညဈေးလို theme လေး လုပ်ပေး'],
      sound: ['Sound pack', 'ရိုက်လိုက်ရင် ထွက်မယ့်အသံ', 'ဖန်ခေါင်းလောင်းသေးသေးလေးတွေလို sound pack လုပ်ပေး'],
      language: ['Language pack', 'Keys၊ rules နဲ့ စာလုံးတွေ', 'Spanish ကို မြန်မာလိုပေါင်းပြီး ရိုက်လို့ရမယ့် language pack လုပ်ပေး'],
    },
    say: 'ပြီးရင် ဒီလိုပြောလိုက် -',
    copy: 'Copy for your agent', copied: 'Copied', read: 'ဘာတွေရေးထားလဲ ကြည့်မယ်', guide: 'လူဖတ်ဖို့ guide',
    workshopTitle: 'Workshop',
    workshop: 'Agent ရေးပေးတာ paste ချလိုက်၊ file တွေရှိရင်လဲ ဆွဲထည့်လိုက်။ မှားတာရှိရင် ပြောပြပြီး ကီးဘုတ် preview ပါ ပြပေးမယ်၊ zip လဲ လုပ်ပေးတယ်။ အကုန် ကိုယ့် browser ထဲမှာပဲ လုပ်တာဆိုတော့ ဘာမှ upload မတင်ဘူး။',
    workshopLink: 'Workshop ဖွင့်မယ်',
  },
  footer: { made: 'လေးစားလဲလေးစား ရွဲ့လဲရွဲ့ရင်း လုပ်ထားတဲ့သူ', credits: 'Credits', source: 'Source', guides: 'Guides' },
};

const tlh = {
  title: 'Ikkensei: wa’ SeHlaw QaQ, loS qech qab',
  nav: { home: 'juH', about: 'lut', packs: 'yItlhap', make: 'yIchenmoH', privacy: 'pegh' },
  tester: 'yIwaH!',
  hero: { h1: ['wa’ SeHlaw QaQ.', 'loS qech qab.', 'wa’ QoQ chuS.'], try: 'yIQoy!' },
  ideas: { h2: 'loS qech qab' },
  good: { h2: 'SeHlaw QaQ' },
  quiet: { h2: 'pegh yIpol!' },
  yours: { h2: 'yIchenmoH!' },
  extras: { h2: 'latlh' },
  end: { h2: 'yIwaH!' },
  about: { h1: 'bortaS bIr jablu’DI’ reH QaQqu’ nay’.', thanksTitle: 'batlh' },
  packs: { h1: 'yItlhap!' },
  make: { h1: 'yIchenmoH!' },
  gloss: {
    hero: 'One good control panel. Four bad ideas. One noisy music.', ideas: 'Four bad ideas', good: 'The good control panel', quiet: 'Keep the secret!',
    yours: 'Create it!', extras: 'Another one', end: 'Test it!', about: 'Revenge is a dish best served cold.', thanks: 'With honour', packs: 'Take it!', make: 'Create it!',
    nav: { home: 'Home', about: 'Story', packs: 'Take it', make: 'Create it', privacy: 'Secret' },
    tester: 'Test it!',
  },
  notice: 'nuqneH! Only the important parts are in Klingon. For the rest, there is now a Klingon language pack, so someone can type it.',
};

const merge = (base, over) =>
  Object.fromEntries(Object.entries({ ...base, ...over }).map(([k, v]) => [
    k, v && typeof v === 'object' && !Array.isArray(v) && base[k] ? merge(base[k], over?.[k] ?? {}) : v,
  ]));

// Browsers would break a line inside these words, so an invisible joiner holds them together
const glue = (x) => {
  if (typeof x === 'string') return x.replaceAll('ရွဲ့ချင်', 'ရွဲ့\u2060ချင်');
  if (Array.isArray(x)) return x.map(glue);
  return x && typeof x === 'object' ? Object.fromEntries(Object.entries(x).map(([k, v]) => [k, glue(v)])) : x;
};

export const TEXT = { en, my: glue(merge(en, my)), tlh: merge(en, tlh) };

/** For pages in src/pages/[...lang]: English has no prefix. */
export const langPaths = () => Object.keys(LANGS).map((lang) => ({ params: { lang: lang === 'en' ? undefined : lang }, props: { lang } }));
export const href = (lang, path = '') => (lang === 'en' ? '/' : `/${lang}/`) + path;
/** The language of text that isn't a heading. Klingon pages are mostly in English. */
export const bodyLang = (lang) => (lang === 'tlh' ? 'en' : lang);
