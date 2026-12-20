# Where to Watch

A personal Fire TV app that answers one question: **which service has this movie or TV show right now?**
Type a title with the remote, pick a result, and the app shows where it streams in the US:

- **Subscription** (Netflix, Hulu, Max, …)
- **Free** (with ads or free, e.g. Tubi, Pluto TV)
- **Rent** and **Buy**

The services you pay for are highlighted and listed at the top ("On your services: …").
Availability is checked fresh every time you open a title, because titles move between services often.

There is also an **iPhone version**: a web page you add to your Home Screen (see "iPhone" below).

Data comes from [TMDB](https://www.themoviedb.org); TMDB's where-to-watch data is provided by JustWatch.

Works on: Fire TV Stick 4K (1st gen), Fire OS 6 / Android 7.1, and newer Fire OS devices.
It does not work on Vega OS devices.

---

## One-time setup

### A. TMDB access token (on your Mac)

TMDB says its sign-up pages are not made for phones, so use a computer.

1. Create an account at https://www.themoviedb.org/signup and confirm your email.
2. Go to https://www.themoviedb.org/settings/api (account settings → **API**) and request a
   **Developer** (non-commercial) key. TMDB's FAQ: the API "is free to use for non-commercial
   purposes as long as you attribute TMDB". For the application URL you can use
   `https://github.com/YOUR-USERNAME/tv-where-to-watch`.
3. On the same page, copy the **API Read Access Token**: the **long** value, usually starting
   with `eyJ`. Not the short "API Key". Keep it in a note; you'll paste it on your iPhone in step C.

### B. Build and install

1. GitHub builds the app on every change to `main` (**Actions** tab → "Build APK"; you can also
   click **Run workflow**). When it finishes, the app is at:

   `https://github.com/YOUR-USERNAME/tv-where-to-watch/releases/latest/download/tv-where-to-watch.apk`

2. On the Fire TV, open **Downloader**, enter that address and install.
   Later builds install over the old one with the same address.

### C. First run

1. Open **Where to Watch**. The first time, it shows a QR code, an address like
   `http://192.168.1.23:8765/` and a 6-digit PIN.
2. Scan the QR code with your iPhone camera (the QR code includes the PIN). Your iPhone must be on
   the same Wi-Fi as the TV.
3. Paste the **API Read Access Token** and tap **Save**. The TV checks the token with TMDB first;
   if TMDB rejects it, the page says so. When it works, the TV returns to the search screen.
4. Choose **My services** and select the services you pay for (type in the filter box to find one
   quickly). They are saved on the TV.

---

## Using it

| Screen | Do | Result |
|---|---|---|
| Search | Select the search box, type with the on-screen keyboard, press Search | Movies and TV shows matching the title |
| Search | Select a result | Where to watch it |
| Title | ▲ ▼ ◀ ▶ | Move through the services (the screen scrolls) |
| Title | Select a service | Open that service's app (then search for the title there) |
| Title | Hold Select on a service | Choose which installed app opens that service |
| Search | **My services** | Select or unselect the services you pay for |
| Search | **Setup** | Enter a new TMDB token (same QR code steps) |
| Search | **About** | TMDB and JustWatch attribution |

Your services appear with a blue outline and first in each row.

**Opening a service:** TMDB doesn't provide links to a title inside a service's app, so the app
opens the service's app at its home screen and reminds you of the title to search for. It finds
the app by comparing the service name with the names of the apps installed on the TV (for example
"Disney Plus" → "Disney+"; Amazon channels and Amazon's rent/buy store open Prime Video; Apple TV
channels open Apple TV). If it can't tell, it lists your installed apps so you can pick one, and
remembers your pick. Hold Select on a service to change it.

## iPhone

The same app as a web page, at **https://galaxybry.github.io/tv-where-to-watch/**
(hosted by GitHub Pages from the `docs/` folder of this repository).

1. Open the address in **Safari** on the iPhone.
2. Tap **Share**, then **Add to Home Screen**, then **Add**.
3. Open **Where to Watch** from the Home Screen icon and paste your TMDB **API Read Access Token**
   in Setup. Do this from the icon, not in Safari: the Home Screen app and Safari keep separate
   storage, so a token saved in Safari isn't seen by the icon.
4. Choose **My services** and tick the services you pay for.

Search, results and highlighting work like the TV app. Tapping a service:

- **Netflix, Hulu, Disney+, Prime Video** (also Amazon rentals and Amazon channels): opens the app
  at its home screen, with a reminder of the title to search for. These app links (`nflx://`,
  `hulu://`, `disneyplus://`, `aiv://`) come from community lists, not from Apple or the services.
  A web page can't check whether an app is installed, so if the page is still showing 2 seconds
  later it opens TMDB's watch page instead (Safari may first say the address is invalid).
- **Other services:** opens TMDB's watch page for the title; tapping the service there goes
  (through JustWatch) to the title on that service.
The token and your services are stored only in that phone's browser storage, never in this repository.

## Known limits

- **US only.** The region is fixed to the US (`Tmdb.REGION` in the TV app, `REGION` in `docs/index.html`).
- **Accuracy:** results are only as current as TMDB/JustWatch data.
- **No direct title links:** TMDB's docs say its where-to-watch data does not include deep links.
  Amazon has also been reported (2023, not confirmed by Amazon) to forbid Fire TV apps from
  opening content inside other streaming apps. So the app opens the service's app, not the title.
- The setup page on the TV (`http://TV-IP:8765/`) is only open while the Setup screen is showing,
  and it needs the PIN shown on the TV. After 5 wrong PINs it locks until you reopen Setup.
- The token travels from your iPhone to the TV over your home Wi-Fi without encryption, once,
  during setup. Do the setup on a Wi-Fi network you trust. It is stored only on the TV.
- The signing key (`app/wheretowatch.keystore`) is in the repository, so updates install over older
  versions. Someone with the key could build an app that installs over yours, but only by
  sideloading it onto your TV.

## Attribution

This product uses the TMDB API but is not endorsed or certified by TMDB.
Where-to-watch data is provided by JustWatch.
