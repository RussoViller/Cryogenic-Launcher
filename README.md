<div align="center">

# ❄️ Cryogenic Launcher

### A modern, futuristic and gamer-focused Minecraft launcher experience for Android.

**Release:** `r1.8.3 - Part 2 HF` · **Platform:** Android · **Package architecture:** `arm64-v8a / armeabi-v7a`

[RussoViller WebPage](https://russoviller.github.io/RussoViller-WebPage/index.html#inicio)

</div>

---

## About

**Cryogenic Launcher** is an Android launcher **created by RussoViller**. It aims to bring Minecraft: Java Edition-related features together in a modern interface with its own visual personality, inspired by ice, futuristic technology and gaming aesthetics.

Its visual identity combines dark panels, translucent surfaces, glowing outlines, and shades of ice blue, cyan and turquoise. The goal is to create the feeling of a futuristic, frozen system while keeping navigation and features organized.

> **Cryogenic Launcher — created by RussoViller.** Any copy, modified or not, must keep the creator's credits, and no one may claim to be its creator or owner (see [RVCLapk1.1](RVCLapk1.0.md)).
>
> **Cryogenic Launcher is an independent project, and its official version is developed and published by RussoViller.** It is not an official Zalith Launcher 2 product, is not endorsed by the Zalith Launcher 2 developers, and must not be represented as the original project.

## ✨ Features

- **Frozen futuristic interface:** a custom visual direction featuring cool colors, translucent panels and luminous details.
- **Liquid Glass interface:** an optional glass style for the whole launcher, turned on from the top bar with an entrance cutscene (can be skipped in the settings).
- **Gamer-oriented experience:** organized navigation and interface elements designed with Minecraft players in mind.
- **Account management:** a dedicated area to view and manage accounts added to the launcher.
- **Skin management:** character previews, saved skins and related customization options, subject to the integrations available in the release.
- **Download center:** dedicated sections for Mods, Shaders, ModPacks, Textures, Worlds and other Minecraft-related content.
- **Virtual cursor customization:** cursor style options and guidance for selecting images and configuring cursor behavior.
- **Integrated RV WebPage:** access to the project's website through an area inside the launcher.
- **In-game menu:** music player (with a floating player), ChunkBase map, and installation of textures and shaders from CurseForge or Modrinth without leaving the game.
- **Renderers:** includes the LTW and MobileGlues renderers among the available options, with MobileGlues settings inside the launcher.
- **Streamer mode:** widgets, images and GIFs, and texts placed over the game.
- **File manager:** navigation through launcher directories and files, with up to 5 favorite folders.
- **DelChunk:** a map of your worlds to select and delete chunks, with backup before saving.
- **ChunkBase:** a biome and structure map generated from the world seed, with biome and structure catalogs, a cave biome layer with adjustable height, slime chunks, bastion types and End Cities with or without a ship, saved coordinates and go to a typed coordinate.
- **Gamepad:** support for wired and Bluetooth controllers, with full button remapping.
- **Performance options:** high-performance CPU cores (with a dedicated core for the render thread), forced maximum refresh rate and a direct game surface (SurfaceView).
- **Mod compatibility:** sound for mods that use Java Sound and the Android file picker for mods that open file dialogs.
- **TikTok Live:** stream the phone screen to TikTok (up to 720p 60 FPS) with microphone and internal audio, live chat in the game, screen lock with a custom PNG and a live preview in the launcher and in game.
- **Secondary Version:** a second installed version running in a floating window over the game (devices with 12 GB of RAM or more).
- **HUD systems:** Cryogenic, FCL and PojaRush HUDs, each with its own editor, PNG images on buttons, Zalith 1 / Pojav / Mojo conversion, PojaRush Bedrock HUDs, and switching the HUD system in game.
- **Launcher Mods (.cmod):** CryoMods that add features to the launcher and act inside the game, with optional sidebar buttons.
- **Themes:** gradient themes (Cryogenic, Apple, Volcanic, Marine, Galaxy and more), custom colors and Liquid Glass.
- **Save Settings:** export and import the launcher configuration (.cryoconf), including HUDs.
- **Settings:** a central area for application options and visual customization.

*Feature availability may depend on the app version, internet access, Android permissions and external services.*

## 🧊 Visual identity

Cryogenic Launcher was designed around a recognizable visual language:

| Element | Visual direction |
|---|---|
| Colors | Ice blue, cyan, turquoise and deep navy |
| Surfaces | Dark, translucent and rounded panels |
| Highlights | Glowing borders and gradient accents |
| Atmosphere | Futuristic, technological, icy and gamer-oriented |
| Navigation | Organized side navigation and content panels |

## 🖥️ Interface sections

### Accounts and customization

The Accounts screen shows the account in use on a pass card and every saved account in a deck, with quick actions. The wardrobe shows the character on a turntable stage with saved skins, capes and a built-in browser for skin sites.

### Download center

The download interface organizes content into categories such as:

- Mods
- Shaders
- ModPacks
- Textures
- Worlds
- Minecraft and related content

It also includes filters and item information.

### Virtual mouse cursor

The cursor settings screen provides different cursor styles, visual examples and instructions for choosing an image and setting its click point.

### RV WebPage

The launcher includes an integrated area for accessing the project website:

**https://russoviller.github.io**

### File manager

The file manager displays launcher directories and allows navigation through files accessible within the permissions granted by Android.

## 🧬 Base project and acknowledgements

Cryogenic Launcher is **RussoViller's own project**, with its own name, visual identity, interface, features and direction. It started from the code of **[Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2)** as a development base, and the parts of the code that come from it are credited to their original authors.

Cryogenic Launcher is not the official Zalith Launcher 2 project and is not affiliated with or endorsed by its developers.

**License of the inherited code:** the parts derived from Zalith Launcher 2 follow its license, **GNU GPL-3.0**, including the additional terms published by its authors. In practice this means:

- The original copyright and license notices in the inherited code are kept.
- The source code of each release is made available.
- The app keeps a different name from the original and shows, in the app, that it is a modified version, as the Zalith Launcher 2 terms require.

The ChunkBase tab uses **[cubiomes](https://github.com/Cubitect/cubiomes)** (MIT License) for biome and structure generation.

Other credits: the TikTok live uses **[RootEncoder](https://github.com/pedroSG94/RootEncoder)** (Apache-2.0); the scroll effect comes from **[Miuix](https://github.com/compose-miuix-ui/miuix)** (Apache-2.0); the FCL HUD system ships the default HUD of **[Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher)** (GPL-3.0); the PojaRush HUD icon and the PojaRush Bedrock HUD system come from **[PojaRush](https://github.com/WandersTest3/Pojarush_Test3)** by WandersTest3, used with the author's permission.

**References:**
- [Zalith Launcher 2 — official repository](https://github.com/ZalithLauncher/ZalithLauncher2)
- [cubiomes — official repository](https://github.com/Cubitect/cubiomes)
- [GNU GPL-3.0 — license text](https://www.gnu.org/licenses/gpl-3.0.html)

## 📱 Release information

| Item | Details |
|---|---|
| Application | Cryogenic Launcher |
| Version | `r1.8.3 - Part 2 HF` |
| APK filename | `CryogenicLauncher-r1.8.3-Part-2-HF-arm64-v8a.apk/CryogenicLauncher-r1.8.3-Part-2-HF-armeabi-v7a.apk` |
| APK filename (IS) | `CryogenicLauncher-r1.8.3-Part-2-HF-arm64-v8a-IS.apk/CryogenicLauncher-r1.8.3-Part-2-HF-armeabi-v7a-IS.apk` |
| Package architecture | ARM64/ARM32 (`arm64-v8a/armeabi-v7a`) |
| Platform | Android |
| Project identity | RussoViller |
| Website | [russoviller.github.io](https://russoviller.github.io) |

These APKs are built for ARM64 and ARM32 devices. The **IS** (Internal Storage) APKs keep the game files in the `CryogenicLauncher` folder of internal storage and install alongside the regular version. Compatibility with a particular device also depends on the Android version and the application's requirements.

## 📥 Installation

1. Download the APK provided by the project maintainer.
2. Open the APK file on your Android device.
3. If Android asks for permission, allow installation from that source.
4. Complete the installation and launch Cryogenic Launcher.

Only install APK files from sources you trust.

## 🧩 Source code and CryoMods

The full launcher source code is in this repository. Build instructions are in [`BUILDING.md`](BUILDING.md).

**Launcher Mods (.cmod)** add new features to the launcher itself and, with CryoMod API 2, can also act inside the game (overlays over the game, keys and mouse, chat, game log, extra Java/Minecraft arguments). Install them in **Settings › Launcher › Launcher Mods** and use them from the **CryoMods** page.

- [`CryoMod-Tutorial.txt`](CryoMod-Tutorial.txt): step-by-step guide, API reference and tips, including how to ask an AI to write a mod.
- [`CryoMod-Example.cmod`](CryoMod-Example.cmod): a ready example to install and study.
- [`CryoMod-CryoHUD.cmod`](CryoMod-CryoHUD.cmod): API 2 example (in-game HUD, quick command, auto-walk, chat alerts).
- [`cmod-sdk`](cmod-sdk): build script and the example source.
- API: [`CryogenicLauncher/src/main/java/com/russoviller/cryogenic/cmod/api`](CryogenicLauncher/src/main/java/com/russoviller/cryogenic/cmod/api).

## ⚖️ Licensing

Cryogenic Launcher includes third-party components and code based on Zalith Launcher 2. **A single proprietary license cannot replace the licenses that apply to those components.**

- **Inherited or derivative code covered by GPL-3.0:** remains under GPL-3.0 and its applicable terms.
- **Third-party libraries and components:** remain under their respective licenses.
- **Original Cryogenic materials:** the name, branding, logo, original artwork, visual identity and original project materials are covered by `RVCLapk1.0.md` only to the extent that they are owned by this project and are not subject to another license.

See [`RVCLapk1.0.md`](RVCLapk1.0.md) (**RVCLapk1.1**) for the full terms.

### Attribution required (GPL-3.0, Section 7)

- Every copy, modified or not, must keep visible in the app: **"Cryogenic Launcher — created by RussoViller"**, the official repository link and the creator credits.
- No one may claim to be the creator or owner of Cryogenic Launcher or present a copy as the official release. Modified versions must state: **"Based on Cryogenic Launcher by RussoViller."**
- Republishing the Launcher under another name while removing these credits is prohibited and terminates the right to distribute it.
- Official APKs are signed with RussoViller's certificate (SHA-256 `c73a7377aa07507b2f215291c91f0e2f88e16e3b88219affcef56518ac30aa56`). Copies signed with another certificate show an **unofficial copy** warning inside the Launcher.

## ⚠️ Notices

- Cryogenic Launcher is an independent project, officially developed and published by RussoViller.
- Minecraft is a trademark of its respective owners. This project does not claim official affiliation with Mojang or Microsoft.
- Zalith Launcher 2 is a third-party project. Its authorship and rights remain acknowledged.
- Features relying on external services may change or become unavailable.
- Do not publish passwords, access tokens or other private credentials in screenshots, logs or public posts.

---

<div align="center">

**Cryogenic Launcher r1.8.3 - Part 2 HF**

*Freeze the limits. Play beyond.*

Developed under the **RussoViller** identity.

[RussoViller WebPage](https://russoviller.github.io/RussoViller-WebPage/index.html#inicio)

</div>
