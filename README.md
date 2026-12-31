# Pinit

An unofficial Pinterest client for Android, built the way PebbleTube is built: Kotlin, Jetpack Compose,
Material 3, the Pebble design system, and your own account session carried by cookies.

Pinit is not affiliated with Pinterest, Inc. It talks to Pinterest's own web resource API with the
session cookies your browser login earned.

## What it does

- **Sign in with cookies** — a real Pinterest login page in a WebView; the cookies that page ends up
  with are the session, exactly like PebbleTube signs in to YouTube.
- **Home feed** — Pinterest's own recommendations for your account, two columns of pins.
- **Search** — pins, boards and people, with the search box's suggestions.
- **Pin closeup** — the full image, title, description, pinner, saves, comments (read and post),
  and "More like this" pins.
- **Save** — save a pin to any of your boards (or Quick saves) straight from the closeup.
- **Boards** — your boards, board pins, and creating a new board.
- **Profile** — your stats and boards; other people's profiles too.
- **Appearance** — Pebble sage in light, dark, pitch black, or follow the system.

## How the connection works

| Piece | Detail |
|---|---|
| Session | `csrftoken`, `_pinterest_sess`, `_auth` cookies captured from the WebView login |
| API | `https://www.pinterest.com/resource/<Name>/<action>/` with `source_url` + `data={options,context}` |
| Headers | `x-csrftoken` mirroring the cookie, `x-pinterest-appstate: active`, `x-requested-with`, `x-pinterest-pws-handler`, `x-app-version` |
| Images | `i.pinimg.com` fetched with the Pinterest referer (Coil + OkHttp) |

## Building

```
./gradlew :app:assembleDebug
```

CI builds a debug APK on every push (`Actions → Build APK`).

## Design

The palette, shapes and type scale come from PebbleTube's Pebble design system (`ui/theme/PebblePalette.kt`,
`PebbleType.kt`, `PinitTheme.kt`): a sage page, flat cards with wide radii, ink and muted ink, one accent
used only as a fill.
