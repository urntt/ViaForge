<!--suppress HtmlDeprecatedAttribute -->
<div align="center">
  <img src="https://raw.githubusercontent.com/ViaVersion/ViaForge/master/src/main/resources/icon.png" width="150" alt="ViaForge logo">
  <h1>ViaForge</h1>
  <a href="https://files.minecraftforge.net/net/minecraftforge/forge"><img src="https://img.shields.io/badge/Mod%20Loader-Forge-lightyellow?logo=data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAACAAAAAYCAYAAACbU/80AAAAAXNSR0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAAJcEhZcwAADsMAAA7DAcdvqGQAAALySURBVEhLtZZPaBNBFMbzz42NtoII0aCiRQURVGIFEak3URFEEHqUCkVsPZSKoHjQiwjiQb1UFOlBUXoS0XjowYte1JutF6kKUtYIUQpN1k3zz9+bndos3TabNPng4817b+Z7Mzs7sxtoFKVSaV25XO6BD4vF4nodbi4QD+nmfxDbWqlUnsFfUIHYNZ12gUluI32R/Ed4Uof9g0EGPKVdBUS7nLIumMTbdT7BmLNwjHjOSSuklIAfMLhDN6V9Hx7XrvhrEJtyNOdBfBjzBP5RATcKcDSbzQa1zNJA7A7slTYrGmTwd/Z5tUoCcq+V7NL4DVP07Udjh23b/ooLGHSMwVPY/UJRw97V6QDuJYl54Af9RuBpijb2YqbT6RCr3YTIIQTHEEpiTVEndlj6ENuDW5RYNcj3KZHlAqGD8CrsolgHthv9HPYz+2hIH/y3qqobD5RAM0CxPgTfY3drfx/+NPaG9s+oklUgNm6a5oKj2zAQvI6uje0Xn/Yu2hNsUbJQKBj4k1JYI0/uOfGVavBykM/nIxSRfb7taKvVjUrOsqw425CQNrFeUu+wA7BTYvXC82jkcrlEKBTqjkajbcFg0JIQBfIcpQ+xWEy9AyBMcbEV+vzFrtAUTZXQmKsxrfu54DkBisXpLIVKTkT1s3kqVyKRiGyHraLzhTx1qtAGL6D5yHFrgAmcU8+d/YdWFUuwUQxpeRc8Z05neZPvwQEVqB+zcAKdT9ivLEhOz5hhGF9U1i8YdBS+QOgnnIW1ICfmFnfHzkwmU2tb/APRtbCTI/ZYF/KCfPmO6CGtAadgC0Xki+eFYd2tteDxtlMs7dR04bzuUhcauTblsxx1mi5s17Y14PYLs/q9rDTlLHgBLN6TIfps0EOaB4Tl0zwO/dwDM3CES0tuxZrwdVQQvIm57HgKb4i9ZGLfaK8Kh8MHsD0wLkkgN+RGbj7TcReH3wkkMfIzQrMyyXfilUpUgUe/mfgJmrLyGSb3lInNXdmLIBD4Bw72x5r0eQ99AAAAAElFTkSuQmCC" alt="Mod Loader: Forge"></a>
  <img src="https://img.shields.io/badge/Enviroment-Client-purple" alt="Environment: Client">
  <a href="https://github.com/urntt/ViaForge/releases"><img src="https://img.shields.io/github/v/release/urntt/ViaForge" alt="Latest release"></a>
  <a href="https://github.com/urntt/ViaForge/actions/workflows/build.yml"><img src="https://github.com/urntt/ViaForge/actions/workflows/build.yml/badge.svg" alt="Build Status"></a>

  <p>Client-side ViaVersion implementation for Minecraft Forge</p>
</div>

This is a fork of [ViaForge](https://github.com/ViaVersion/ViaForge) by [Florian Reuth](https://github.com/florianreuth)
and its contributors. The original project has been archived and supports servers up to 26.1. This fork continues it for
Minecraft 1.8.9 and 1.12.2, so that these versions can join newer servers. It isn't affiliated with the ViaVersion
project, so please don't report problems with it there.

## How to (Users)

Download the jar for your Minecraft version from the [releases](https://github.com/urntt/ViaForge/releases) and put it
into the `mods` folder. It replaces the original ViaForge, so remove that one first.

### Supported Client versions

- 1.8.9 (`viaforge-mc189`)
- 1.12.2 (`viaforge-mc1122`)

using the Forge Loader.

### Supported Server versions

- Release (1.0.0 - 26.4.1)
- Beta (b1.0 - b1.8.1)
- Alpha (a1.0.15 - a1.2.6)
- Classic (c0.0.15 - c0.30 including [CPE](https://wiki.vg/Classic_Protocol_Extension))
- April Fools (3D Shareware, 20w14infinite, 25w14craftmine)
- Combat Snapshots (Combat Test 8c)

Dev builds: https://github.com/urntt/ViaForge/actions

If you encounter any issues, please report them on [the issue tracker](https://github.com/urntt/ViaForge/issues).

## How to (Developers)

### How to build

1. Clone the repository with `git clone`.
2. Run `./gradlew build` in the root directory of the repository.
3. The compiled jar files can be found in `viaforge-mc<version>/build/libs`.

Note: Build scripts are made to be run using Java 21. The build also needs a JDK 8 to check the finished jars, which Gradle
downloads if there is none.

### How to update the Via libraries

1. Change the versions in `gradle.properties`, and `newest_server_version` if the update adds one. The versions of the Via
   libraries have to match each other, check which ViaVersion the others were built for.
2. Run `./gradlew build`. The libraries are made for Java 17 and get downgraded to Java 8. The `java8Check` task fails if
   they use something that can't be downgraded; `src/java8` contains the replacements for such classes.
3. Join a server of the new version, with and without `online-mode`.

### Anti cheat integration

ViaForge supports sending a custom payload to transmit player protocol version data to the server. This allows servers
to retrieve a player's protocol version via plugin messages, which can be useful for anti-cheat checks and
version-dependent logic.
For more details on how to use this feature, see
the [Server and Player Details Protocol wiki](https://github.com/ViaVersion/ViaVersion/wiki/Server-and-Player-Details-Protocol).

## Disclaimer

It cannot be guaranteed that this mod is allowed on specific servers as it can possibly cause problems with anti-cheat
plugins.\
***(USE ONLY WITH CAUTION!)***

## License

ViaForge is licensed under the [GNU General Public License v3.0](LICENSE).
