# Changelog

All notable changes to JavaCrypt are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

## [3.1.2] - 2026-12-22

The last release. The program code is the same as in 3.1.1.

### Added

- The release has a jar for Java 27 (`JavaCrypt-jdk27.jar`). The CI tests with Java 27 as well.

### Removed

- Homebrew: the workflow `homebrew.yml`, the script that made the formula, the README section and the secret `HOMEBREW_TAP_DEPLOY_KEY`. The tap `eskopp/homebrew-tap` is deleted. Use the jar of the release or Nix.
- The portable Windows packages, a zip with a native launcher and its own Java runtime made with `jpackage`, and the scripts, tests and jobs for them. JavaCrypt runs on an installed Java, with the jar of the release for the Java version. The Windows packages of earlier releases stay on their release pages.
- Everything for WinGet: the workflow `winget.yml`, its scripts and tests, and the manifest check in the CI. A package made with `jpackage` does not work as a WinGet portable package, because WinGet starts it through a symbolic link and the launcher does not find its `app` folder next to the link. The Windows zip files stay on the release.

## [3.1.1] - 2026-12-09

### Fixed

- The Windows packages have a smaller Java runtime with only `java.base`, which is all the program needs. The runtime of 3.1.0 had the whole JDK, and its file `ct.sym` made the archive scan of WinGet report malware, so the package could not be installed with WinGet. The package test now checks that `ct.sym` is not in the package. The jars are the same as in 3.1.0.

### Changed

- The release workflow no longer submits the release to WinGet. With the smaller runtime the package installs, but the installed program does not start, because the launcher does not work through the link that WinGet makes. The README and `docs/RELEASING.md` say what was found.

## [3.1.0] - 2026-12-09

### Changed

- The release has portable Windows packages for x64 and arm64, built with `jpackage`: a zip with a console launcher and its own Java runtime, so no Java has to be installed. The CI builds and tests them (version, key generation, encrypting, decrypting, a changed file is refused) with no Java on the path. The jars stay as they are.
- The release workflow starts on the tag only, not on a published release as well, so a release made on the web page is not built twice. It no longer replaces a jar that is already attached to the release.

### Added

- A workflow `nix-install.yml` that installs each released tag through the public flake URL with `nix profile install` on Linux and macOS and compares the installed version with the tag. It checks that the flake reference resolves to the commit of the tag, can be repeated by hand with a tag, and installs the commit of a pull request for pull requests.
- A Nix flake (`flake.nix`, `flake.lock`) that builds JavaCrypt from the source with `javac`, for Linux (x86_64, aarch64) and macOS (Apple Silicon): `nix run github:eskopp/JavaCrypt`. The CI builds and checks it. The version comes from `pom.xml`, so a release needs no change. It is not in nixpkgs.
- An automatic submission of each release to the WinGet community repository (`Eskopp.JavaCrypt`) by the workflow `winget.yml`, which can be repeated by hand. It makes the manifests from the published Windows packages, validates them, installs the package with WinGet on Windows and opens one pull request from the fork `eskopp/winget-pkgs`. Microsoft has to merge the pull request before `winget install` works.
- A Homebrew formula in [eskopp/homebrew-tap](https://github.com/eskopp/homebrew-tap), `brew install eskopp/tap/javacrypt`. The release workflow writes it from the published jar of each release (`.github/workflows/homebrew.yml`, `scripts/homebrew-formula.sh`), and the tap installs and runs it on Linux and macOS in its CI. The workflow can be started by hand to repeat a failed update, see `docs/RELEASING.md`.

## [3.0.1] - 2026-12-07

### Fixed

- Encrypting for an RSA key above 8192 bits wrote a file that could not be decrypted, because a reader accepts a wrapped key of at most 1024 bytes. Such keys are refused now.

### Changed

- A file with an empty last chunk after other chunks is rejected. The format document always said such a chunk does not exist, and the writer never makes one.
- `docs/FORMAT.md` says exactly which bytes are encrypted with RSA, that the chunk index is big-endian, how long the wrapped key is, how the end of a stream is found and how version 0 is treated. It has examples of the nonce and names the example files as test data for other implementations.

## [3.0.0] - 2026-12-07

### Added

- `--version` prints the version of the program and of the file format.
- A progress display for files of 8 MiB and more, in a terminal only and on stderr.
- `-f` and `--force` replace an existing output file, see below.
- Documents for the file format (`docs/FORMAT.md`) and the structure of the code (`docs/ARCHITECTURE.md`), and notes on upgrading from version 2 in the README.
- Tests that decrypt example files of every format version, so later versions keep reading older files.

### Changed

- **Breaking:** files are encrypted in a new format. A random AES-256 key per file is wrapped with RSA-OAEP (SHA-256) and the data is encrypted in chunks with AES-256-GCM, see `docs/FORMAT.md`. Truncated, extended, reordered or changed files are detected, and a failed decryption leaves no output file. Files and keys of version 2.x are not supported, use version 2.1.0 for them.
- **Breaking:** keys are PEM files (PKCS#8 and X.509) with 3072 bits instead of serialized Java objects with 1024 bits.
- **Breaking:** an existing output file is no longer overwritten silently, version 2.x did. Add `-f` or `--force` to replace it. The input file is never overwritten, not even with `-f`, and `-genkeys` does the same for key files.
- The private key file is created readable by its owner only on Linux and macOS, version 2.x created it readable by everyone.
- A command with too many arguments fails with exit code 1.
- Error messages for missing, existing and unreadable files name the file.

### Removed

- The serialization of keys and the reflection-based creation of commands.

## [2.1.0] - 2026-12-07

### Added

- `-h` and `--help` print the commands, the default file names and an example. An unknown command is named in the error message.
- Coloured output in a terminal. `NO_COLOR` turns it off, and it is never used for redirected output.
- Exit code `2` when a command fails (`1` stays for wrong usage).
- Clear error messages when a key file is the wrong kind of key or no key file at all.
- `SECURITY.md`, a Codecov coverage badge, issue forms and a description of how to build without Maven.

### Changed

- Each command prints one result line, for example `Encrypted a.txt -> a.enc (27 bytes in, 128 bytes out)`, instead of class names and a byte counter.
- The license is MIT again, as in the first release.
- The main class is named `JavaCryptMain` instead of `MyCryptMain`.

### Fixed

- `-encrypt` accepted only files up to 117 bytes, one RSA block of a 1024 bit key minus the padding, and refused larger files. It processes larger files block by block now.
- Errors were printed but swallowed, and the program still exited with code 0. Failures are now reported and exit with code 2.
- A failed run left a partial output file or overwrote an existing one. The output is written to a temporary file and moved into place on success.
- The cipher was initialised again for every block.
- The byte counter overflowed for input above 2 GiB and showed a negative size.

### Security

- Key files are loaded through an allowlist of key classes, so a manipulated key file can no longer make the JVM instantiate other classes.

The known limitations of the encryption itself are described in [SECURITY.md](SECURITY.md).

## [2.0.1] - 2026-07-15

### Changed

- The README was rewritten and the order of the private and public key arguments in the key generation example was corrected.

### Removed

- The pointless dummy word argument of `-copy`.

### Fixed

- A padding bug when processing the blocks of a file.

## [2.0.0] - 2026-07-15

### Changed

- The build uses Maven with the Maven Wrapper instead of a Makefile.
- The tests run on Linux, Windows and macOS with several JDK versions, and the release gets one JAR per tested JDK.
- The license was changed to GPLv3.

### Removed

- The Makefile and the shell-script variant of the build, and the outdated UML diagram.

## [1.0.4] - 2023-11-19

First release on GitHub, the state of the project when it was uploaded, under the MIT license.

[Unreleased]: https://github.com/eskopp/JavaCrypt/compare/v3.1.2...HEAD
[3.1.2]: https://github.com/eskopp/JavaCrypt/compare/v3.1.1...v3.1.2
[3.1.0]: https://github.com/eskopp/JavaCrypt/compare/v3.0.1...v3.1.0
[3.0.1]: https://github.com/eskopp/JavaCrypt/compare/v3.0.0...v3.0.1
[3.0.0]: https://github.com/eskopp/JavaCrypt/compare/v2.1.0...v3.0.0
[2.1.0]: https://github.com/eskopp/JavaCrypt/compare/v2.0.1...v2.1.0
[2.0.1]: https://github.com/eskopp/JavaCrypt/compare/v2.0.0...v2.0.1
[2.0.0]: https://github.com/eskopp/JavaCrypt/compare/v1.0.4...v2.0.0
[1.0.4]: https://github.com/eskopp/JavaCrypt/releases/tag/v1.0.4
