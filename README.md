# Auto Translate

A [Meteor Client](https://github.com/MeteorDevelopment/meteor-client) add-on that adds an **Auto Translate** section to
the built-in **BetterChat** module. Incoming chat gets translated into your language, right in the game.

```
<argouo3441> en yakın tayga köyü nerede?
[Translated] where is the nearest taiga village? (tr)
```

## Privacy

Auto-translate is **off by default**, and nothing leaves your game unless you switch it on. Your chat messages are only
sent to Google when both of these are true:

- the **BetterChat** module is enabled
- **auto-translate** is toggled on in its settings

With the toggle off, the addon does nothing and makes no network requests. While it is on, incoming chat lines
(including other players' names and messages) are sent to Google's translation service.

With **ignore-self** on (the default), the addon skips your own messages and errs on the side of not sending. A line is
skipped if your username appears in its sender part, or if it contains something you sent in the last 30 seconds
(including whisper commands). If your username can't be read at all, nothing is sent. This is done by text matching,
so it is best effort and not a guarantee.

## Settings

Everything lives inside BetterChat's own settings screen:

```
BetterChat
└─ Auto Translate
   ├─ auto-translate     master toggle, off by default
   ├─ ignore-self        don't translate your own messages, on by default
   ├─ from               dropdown of languages, "Auto detect" by default
   ├─ to                 dropdown of languages, English by default
   └─ debug              show a chat message when a translation fails, off by default
```

With **debug** on, failures show up in chat like this:

```
[HTTP 429] Could not translate message en yakın tayga köyü… Too many HTTP requests (pausing for 60s)
```

Messages longer than 20 characters are cut off with `…`. Other tags you may see are `[Timeout]`, `[Network]`,
`[Parse]` and `[Queue]`.

## Usage

1. Install the addon jar in your `mods` folder next to Meteor Client.
2. Turn on the **BetterChat** module.
3. Open its settings, expand **Auto Translate** and switch on **auto-translate**.
4. Pick your `from` and `to` languages from the dropdowns. They list the languages from Google's translation
   documentation (about 190), such as Turkish, German or Chinese (Simplified).

The translation shows up as an extra line under the original message. Messages already in your target language are
left alone.

## How it works

- A mixin into `BetterChat`'s constructor adds the settings group, so there is no separate module to manage.
- Translation uses Google's unofficial `translate.googleapis.com` endpoint (`client=gtx`). There is no API key and no
  server to host: every client makes its own requests from its own IP.
- Requests run on a background thread so chat never freezes the game. Results are cached, the request queue is
  bounded, and a rate limit response pauses translation for a minute.

## Things to know

- **It's unofficial.** Google can change or restrict the endpoint without notice. If it breaks, the addon fails
  silently unless **debug** is on, in which case you'll see why.
- **Rate limits still apply per user.** A busy server with fast chat can get your IP temporarily blocked. The cache
  and the one-minute backoff after a 429 keep this down.
  - **Game crashes** Your game might crash if commands are being spammed whilst debug mode is turned on. I will work on a fix for this issue
- **Terms of service.** Using the endpoint this way isn't covered by Google's official API terms. That's fine for a
  hobby addon, but for something more durable, DeepL with a user-supplied API key would be the cleaner route.
- **The language lists are fixed.** They come from Google's documentation and are baked into the jar, so languages
  Google adds later won't show up until the addon is updated. The regional variants French (Canadian) and Portuguese
  (Portugal or Brazil) can only be chosen as a target, not as a source.
- **Chat formats vary.** Sender detection is text matching and expects a separator like `>`, `:` or `»` near the
  start of the line. When it can't find one, ignore-self skips any line that mentions your username anywhere. Servers
  with unusual formats may need the patterns in `TranslateHandler` adjusted.

## Building

Requires JDK 25. The Minecraft and Meteor versions are set in `gradle/libs.versions.toml` and must match the Meteor
Client build you run.

```
./gradlew build
```

The jar ends up in `build/libs`.

## License

CC0-1.0, inherited from the Meteor addon template.
