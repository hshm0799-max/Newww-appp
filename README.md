# JalRaksha

JalRaksha is a water-awareness app with an Android client and a responsive browser preview.

## Run the web app locally

From the repository root, start a static web server:

```sh
python3 -m http.server 8000
```

Open [http://localhost:8000](http://localhost:8000). The browser version includes household water logging, daily goals, leak-alert review, community and learning pages, and previews of the JalRaksha modules.

The browser preview saves its sample data in local storage on the current device. It does not connect to Firebase, sync data between users, or provide live maps, sensors, messaging, payments, or sign-in.

## Publish

The GitHub Pages workflow in `.github/workflows/jekyll-gh-pages.yml` publishes the static site from the repository root when changes are pushed to `main`. Enable GitHub Pages with **GitHub Actions** as the build and deployment source in repository settings.
