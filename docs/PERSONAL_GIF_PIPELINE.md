# Personal GIF & Public Artwork Pipeline

PresenceForge separates **in-app offline previews** (`res/drawable/tpl_*.png` and `res/raw/anim_*.gif`) from **Discord-deliverable public artwork** hosted on [`Phaindcrd/PresenceForge-assets`](https://github.com/Phaindcrd/PresenceForge-assets) via GitHub Pages (`https://phaindcrd.github.io/PresenceForge-assets/assets/`).

Local Android paths (`file://`, `content://`, `android.resource://`, `/storage/`, `/data/`) are **never** sent to Discord.

---

## 1. Folder Structure in `Phaindcrd/PresenceForge-assets`

Keep the 46 built-in static PNG files at `assets/tpl_*.png` untouched so existing presets and saved references never break. Place owner-supplied personal GIFs under category folders:

```text
Phaindcrd/PresenceForge-assets/
├── manifest.json
├── scripts/
│   ├── validate_assets_manifest.py
│   └── generate_manifest.py
├── .github/workflows/
│   └── validate-assets.yml
└── assets/
    ├── tpl_*.png                     # 46 built-in static PNGs (preserved)
    └── gif/
        ├── anime/                    # e.g. sakura_drift.gif
        ├── eboy-egirl/               # e.g. chrome_heart_y2k.gif
        ├── cybercore/                # e.g. neon_grid_loop.gif
        ├── gaming/                   # e.g. ranked_hud.gif
        ├── emo-gothic/               # e.g. midnight_rain.gif
        ├── lofi-dreamcore/           # e.g. vinyl_night.gif
        ├── romantic-soft/            # e.g. ribbon_cloud.gif
        ├── rhythm-indie/
        ├── minimal-retro/
        └── meme-seasonal/
```

Do not commit empty placeholder directories or fake/placeholder GIFs.

---

## 2. Asset Quality & Budget Rules

Enforced automatically by [`tools/assets-pipeline/validate_assets_manifest.py`](../tools/assets-pipeline/validate_assets_manifest.py):

| Rule | Budget / Constraint |
| --- | --- |
| Filenames | Lowercase ASCII `[a-z0-9_-]`, descriptive, no spaces or `..` |
| Public URL length | `<= 300` characters (Discord `ActivityAssets` limit) |
| Dimensions | `64x64` to `2048x2048` (`512x512`–`1024x1024` 1:1 recommended) |
| File size | `<= 8 MiB` for GIF / WebP / AVIF; `<= 2 MiB` for PNG |
| Animation check | Assets marked `"animated": true` must contain `>= 2` frames |
| Deduplication | Unique `id`, unique `path`, and unique `sha256` across all entries |
| Provenance | `originalFilename`, `attribution`, and `permission` recorded per entry |

---

## 3. Adding Personal GIFs (Zero App Code Changes Needed)

1. Copy [`validate_assets_manifest.py`](../tools/assets-pipeline/validate_assets_manifest.py), [`generate_manifest.py`](../tools/assets-pipeline/generate_manifest.py), and [`assets-repo-validate.yml`](../tools/assets-pipeline/assets-repo-validate.yml) into `Phaindcrd/PresenceForge-assets` (`scripts/` and `.github/workflows/validate-assets.yml`).
2. Add your authorized GIF files into `assets/gif/<category>/<descriptive_name>.gif`.
3. Generate and validate `manifest.json`:
   ```bash
   python3 scripts/generate_manifest.py --repo-root . --output manifest.json
   python3 scripts/validate_assets_manifest.py --manifest manifest.json --repo-root .
   ```
4. Edit the new entries in `manifest.json` to set `presetIds` (optional direct preset overrides, e.g. `["anime_sakura_blade"]`), `categories`, `originalFilename`, `attribution`, and `permission`.
5. Commit and merge into `Phaindcrd/PresenceForge-assets` `main` **first**, wait for GitHub Pages deployment to complete, and verify:
   ```bash
   curl -I https://phaindcrd.github.io/PresenceForge-assets/manifest.json
   curl -I https://phaindcrd.github.io/PresenceForge-assets/assets/gif/<category>/<name>.gif
   ```
   Confirm `HTTP/2 200` and `content-type: image/gif` (no broken redirects).
6. In the PresenceForge Android app, open **Library → Images → Public Artwork Catalog → Refresh**. The app fetches `manifest.json` through `SafeImageHttpClient` (enforcing HTTPS, SSRF IP filtering, and size caps) and registers every verified asset key dynamically into `BuiltInArtworkUrlResolver` without requiring an APK rebuild.

---

## 4. Discord Social SDK Delivery & Physical-Device Verification Checklist

Per official [Discord Social SDK `ActivityAssets` documentation](https://discord.com/developers/docs/social-sdk/classdiscordpp_1_1ActivityAssets.html) and [Setting Rich Presence](https://docs.discord.com/developers/discord-social-sdk/development-guides/setting-rich-presence):
- `SetLargeImage`, `SetSmallImage`, and `SetInviteCoverImage` each accept a 1–300 character Discord Portal asset key **or** an external image URL.
- Unlike Developer Portal uploads (static PNG/JPG/WebP only), external URLs support **GIF, animated WebP, and AVIF**.

Before declaring end-to-end Discord GIF playback verified, test on a physical Android device signed into Discord:
1. Confirm the asset URL returns `HTTP 200` and `image/gif` without authentication.
2. Apply the preset in PresenceForge and confirm `EngineResult.Success`.
3. Inspect your own Discord mobile profile and desktop profile: confirm the artwork renders in `large_image` / `small_image`.
4. Inspect the presence from a **second permitted Discord account** to confirm public visibility.
5. Verify separately whether Discord plays the GIF animation or renders a static first frame on both Discord Android and Discord Desktop.
