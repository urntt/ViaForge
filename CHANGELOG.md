# Changelog

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

## [4.5.0] - 2026-12-30

The first version of this fork, based on the archived ViaForge 4.4.0 for Minecraft 1.8.9 and 1.12.2.

### Added

- Support for joining 26.2, 26.3, 26.4 and 26.4.1 servers, including the new login of 26.4 (X25519 key exchange, and
  encryption and compression that start once the client has confirmed them), which also works on Java 8.
- The build checks the finished jars on Java 8: everything they refer to has to exist there, and ViaVersion has to load
  with a path to the newest supported server version.

### Changed

- Update to ViaVersion and ViaBackwards 5.13.2, ViaRewind 4.2.1, ViaAprilFools 4.3.0 and ViaLegacy 3.1.0.

### Fixed

- The first server joined after starting the game could disconnect the player with an `ArrayIndexOutOfBoundsException`
  when certain items were received.
