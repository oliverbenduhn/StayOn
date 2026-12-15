# StayOn artwork

These terms cover the mascot, cup illustrations, logo, launcher layers and Quick Settings and notification symbols, including their exports and their reproduction in screenshots. They are separate from the [Apache license](LICENSE) for original code, documentation and translations. They apply only to rights actually held. No exclusivity or blanket trademark permission is claimed.

* You may share the unmodified, officially signed APK for free with its origin clear. [GitHub Releases](https://github.com/oliverbenduhn/StayOn/releases) is the sole official distribution channel.
* You may keep the graphics in private builds, internal tests and contributions to StayOn.
* For a separate public distribution, including a free APK signed with your own key, use your own name and artwork.
* Reports, reviews, videos and tutorials about StayOn may include the artwork and screenshots, including in commercial media. Do not imply an official partnership.
* Ask the project owner before using the mascot independently in another app, on products or for merchandise, where permission is required.

## Replacing the identity

1. In `app/src/main/res/values*/` replace StayOn in all product names and messages, including the notification channel. Update privacy text, documentation and screenshots. Use a distinct application ID for your distribution.
2. Inspect `app/src/main/AndroidManifest.xml` and `app/src/main/res/drawable*/`. Replace the launcher icon and all referenced foreground, background and monochrome layers. Replace `ic_coffee_hot.xml` and `ic_coffee_cold.xml` with distinct active and inactive symbols. Preserve resource names and any animation targets.
3. Replace every cup illustration used by the settings screen, including setup, error, active and ended states. Replace exported logos and screenshots. Search for references with `git grep -inE 'coffee|mascot|launcher|cup|StayOn' -- app/src/main`. Distinguish internal identifiers from visible product names.
4. Build with `./gradlew :app:assembleDebug` and check every state in light and dark mode. Verify the app list, launcher masks, tile picker, both tile states and ongoing notification on a device.

## Provenance

The project owner generated the original concept from a text prompt in Google Gemini. The design process included AI-assisted vector work. See the [asset inventory and its limitations](https://github.com/oliverbenduhn/StayOn/issues/32) and [permitted uses](https://github.com/oliverbenduhn/StayOn/issues/33). The original archive is private. The contract type and exclusive rights have not been established. Before release compare shipped assets with the inventory and document changes. Resolve concrete concerns or replace affected graphics before distribution.

[Android resources](docs/mascot.md) in `app/src/main/res/drawable/` include `mascot_*.xml` for the five expressions, `launcher_*.xml` and `ic_launcher.xml` and `ic_monochrome.xml` for the launcher, and `ic_coffee_*.xml` for the tile, including the shared active notification icon. These are Android adaptations of the variant F drawings and system symbols recorded in the inventory.
