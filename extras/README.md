# Extras for a Xiaomi TV Box (MiTV-AFKR0)

Personal additions made for one box. They are separate from UrTV's own apps, which are unchanged.

- `keeper/`: «حارس الأزرار». After a restart it brings back Key Mapper's Expert Mode (the remapped remote buttons) and the
  AirPlay receiver. It also keeps the box reachable while the TV is off, so the Google TV phone app can turn it on; turns the
  TV off after 15 minutes with nothing playing and no remote use; and restarts the box quietly about once a week, between 4 and 5 at night.
- `watch/`: «المشاهدة», an app that opens one saved link full screen. The link is stored on the box, not here.
- `airplay-keep-video.patch`: an experiment for [android-airplay-server](https://github.com/jqssun/android-airplay-server)
  v0.0.36 (GPL-3.0, and so is this patch). It keeps an AirPlay video playing when another app on the phone takes over. No
  longer installed on the box: the official version is back. It expects the official release's armeabi-v7a libraries in `app/src/main/jniLibs`.

In the main folder (they expect the repository in `C:/UrTV`):

- `set-link.bat` / `set-link.sh`: change the link that «المشاهدة» opens.
- `restart-remote-buttons.bat` / `restart-remote-buttons.sh`: turn the remapped buttons back on by hand.

To build an app: `KS_PASS=<your password> bash extras/keeper/build.sh` (or `watch`), with Android's build-tools in `C:/UrTV-sdk`.
Signing keys and built APKs are not in the repository. An app built with another key cannot update an installed copy.

An organized list of all the changes, in Arabic: [MY-CHANGES.md](../MY-CHANGES.md).
