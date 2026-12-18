# Security Policy

## Privacy & On-Device Processing

SavePocket runs **100% locally on your Android device**:
- Downloads (`yt-dlp` / `aria2c`) and media conversions (`FFmpeg`) execute directly on the phone without sending links or media to a third-party backend server.
- Optional session cookies captured via the in-app WebView (`CookieSyncManager`) are stored strictly inside app-private storage (`filesDir/ytdlp/cookies.txt`).

## Reporting a Vulnerability

If you discover a security or privacy issue:
1. Please **do not** open a public GitHub issue with exploit details.
2. Open a private security advisory on GitHub (`Security` → `Advisories` → `Report a vulnerability`) or contact the maintainer (`@cid-moosa`).
3. Include steps to reproduce, affected Android version, and suggested impact so it can be patched quickly.
