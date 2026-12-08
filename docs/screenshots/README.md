# Screenshots

The images used by the main [README](../../README.md).

- `app-1-home.png` to `app-4-reports.png`: the app itself in **demo mode** (sample data, "Loja da Ana", no login), saved by `DemoTourTest` on the CI emulator and resized to 540 px wide. The same run films the tour that becomes `docs/assets/demo-tour.gif`.
- `store-1-home.png` to `store-4-reports.png`: the Google Play listing images (1080 × 1920), recreations of the real screens with the same sample data. Kept for the store; the README shows the real captures since 2026-12-08.

## How to refresh them

1. Run **Actions → Demo media → Run workflow** on the branch with the change (it also runs on pull requests that change `DemoTourTest` or the workflow). It never runs on the owner's PC.
2. The video and the four PNGs land in the `demo-media` branch, in a folder named after that branch.
3. In the cloud container (it has ffmpeg): `scripts/make-demo-gif.sh <folder>/tat-tour.mp4` writes `docs/assets/demo-tour.gif`; resize the PNGs to 540 px wide into this folder; commit both in a pull request.

Only demo mode ever appears here, so no real customer data or account details reach this public repository.
