# JavaCrypt

[![Test](https://github.com/eskopp/JavaCrypt/actions/workflows/test.yml/badge.svg)](https://github.com/eskopp/JavaCrypt/actions/workflows/test.yml)
[![codecov](https://codecov.io/gh/eskopp/JavaCrypt/graph/badge.svg)](https://codecov.io/gh/eskopp/JavaCrypt)

A small command-line tool for file encryption with AES-256-GCM and RSA-3072, decryption, key generation, and plain file copying.

Project page: https://javacrypt.erikskopp.de, with slides about how it works: https://javacrypt.erikskopp.de/slides/

> [!NOTE]
> JavaCrypt is the practical part of our seminar paper (Seminarfacharbeit) on cryptology for the Abitur in 2018. The paper was handed in in February 2018 and presented in March 2018. The written paper and earlier states of the code have not been found. I only put the code on GitHub in November 2023, so the dates in the history are from then. [v1.0.4](https://github.com/eskopp/JavaCrypt/releases/tag/v1.0.4) (commit [`c9121e8`](https://github.com/eskopp/JavaCrypt/commit/c9121e8198add0c8276bff824c596c7627b6a32d), 19 November 2023) is the first release and the state of the project when I uploaded it. Most of the rework happened in 2026, and version 3.0.0 has a new encryption and file format, see the [changelog](CHANGELOG.md).

> [!WARNING]
> JavaCrypt is a demo, not a secure tool. It is a school project from 2018 and is not meant for production or for protecting real data. It uses AES-256-GCM and RSA from the Java standard library, but it has never been audited and the private key is not protected by a passphrase. I extend the project when I have time.

## Install with Homebrew

On macOS and Linux with [Homebrew](https://brew.sh), this installs JavaCrypt and the JDK it needs:

```bash
brew install eskopp/tap/javacrypt
javacrypt --version
```

The formula lives in [eskopp/homebrew-tap](https://github.com/eskopp/homebrew-tap) and is updated by the release workflow. Without Homebrew, install Java as described below and run the jar.

## Install on Fedora

On Fedora 44 and 45 (x86_64 and aarch64) the package comes from the Copr project [eskopp/javacrypt](https://copr.fedorainfracloud.org/coprs/eskopp/javacrypt/). It needs a Java runtime (17 or newer) and installs one if there is none:

```bash
sudo dnf copr enable eskopp/javacrypt
sudo dnf install javacrypt
```

The package is made from the jar of the release and updated by the release workflow.

## Install with Nix

The repository has a flake that builds JavaCrypt from the source with `javac`, for Linux (x86_64, aarch64) and macOS (Apple Silicon). Java is part of the package, and the version is the one in `pom.xml`, so every tag is usable at once:

```bash
nix run github:eskopp/JavaCrypt -- --version
nix run github:eskopp/JavaCrypt/v3.0.1 -- -h
nix profile install github:eskopp/JavaCrypt
```

The build checks the program with a short encrypt and decrypt run, the unit tests run in the Maven build of the CI. The flake pins `nixpkgs` in `flake.lock`, update the pin with `nix flake update` in a pull request. It is **not** in nixpkgs, and macOS Intel is not covered.

## Windows package

The release has portable Windows packages with their own Java runtime, for x64 and arm64, so Java is not needed. Download `JavaCrypt-<version>-windows-<x64|arm64>.zip` from the release, unpack it and run `JavaCrypt.exe` in the folder. The executable is not code-signed, so Windows SmartScreen may show a warning.

## Install Java

The only thing you need to install yourself is a JDK (17 or newer).

- **Debian**: `sudo apt update && sudo apt install default-jdk`
- **Arch**: `sudo pacman -S jdk-openjdk`
- **Mac** (Homebrew): `brew install openjdk`
- **Windows** (winget): `winget install EclipseAdoptium.Temurin.21.JDK`

## Build

This project uses [Maven](https://maven.apache.org/) together with the Maven Wrapper, so you don't need
to install Maven yourself - the wrapper downloads it for you on first run.

```bash
./mvnw package      # Linux / Mac
mvnw.cmd package    # Windows
```

This produces `target/JavaCrypt.jar`.

### Build without Maven

The JDK alone is enough, because the program has no dependencies. Maven is only needed for the tests.

```bash
# Linux / Mac
mkdir out
javac -d out $(find src/main/java -name '*.java')
jar --create --file JavaCrypt.jar --main-class javacrypt.JavaCryptMain -C out .
```

```powershell
# Windows (PowerShell)
mkdir out
javac -d out (Get-ChildItem -Path src\main\java -Recurse -Filter *.java).FullName
jar --create --file JavaCrypt.jar --main-class javacrypt.JavaCryptMain -C out .
```

This produces `JavaCrypt.jar` in the project folder. Use it like the Maven build, with `java -jar JavaCrypt.jar` instead of `java -jar target/JavaCrypt.jar`. The version in the manifest comes from Maven, so a jar built this way prints `unknown` as its version for `--version`. Everything else works the same.

## Usage

```
java -jar target/JavaCrypt.jar -genkeys [priv_keyfile] [pub_keyfile]
java -jar target/JavaCrypt.jar -encrypt [pub_keyfile] [ifile] [ofile]
java -jar target/JavaCrypt.jar -decrypt [priv_keyfile] [ifile] [ofile]
java -jar target/JavaCrypt.jar -copy [ifile] [ofile]
java -jar target/JavaCrypt.jar -h
java -jar target/JavaCrypt.jar --version
```

`-h` (or `--help`) prints all commands with their default file names and an example.

`--version` prints the version of the program and of the file format. Encrypting, decrypting and copying a file of 8 MiB or more shows the progress in a terminal. It is written to stderr and never when the output is redirected.

An existing output file is not overwritten. Add `-f` (or `--force`) anywhere after the command to replace it. The input file is never overwritten, not even with `-f`.

The output is coloured in a terminal. Set the `NO_COLOR` environment variable to turn the colours off. They are never used when the output is redirected to a file or a pipe.

The exit code is `0` on success, `1` for wrong usage and `2` if a command failed. On failure an error message is printed to stderr and no partial output file is left behind.

### Generate Keys

Generates a 3072-bit RSA key pair and writes it as PEM files, PKCS#8 for the private and X.509 for the public key, so other tools such as `openssl` can read them. On Linux and macOS the private key file can only be read by its owner. Existing files are only replaced with `-f`.

```shell
java -jar target/JavaCrypt.jar -genkeys priv.key pub.key
```

### Encrypt a File

Encrypts a file using a public key.

```shell
java -jar target/JavaCrypt.jar -encrypt pub.key file.txt file.enc
```

### Decrypt a File

Decrypts a file using the matching private key.

```shell
java -jar target/JavaCrypt.jar -decrypt priv.key file.enc file.dec
```

### Copy a File

A plain file copy, without any encryption.

```shell
java -jar target/JavaCrypt.jar -copy file.txt file_copy.txt
```

## Full Example

An end-to-end walkthrough, from a fresh clone to a verified encrypt/decrypt roundtrip:

```bash
./mvnw package

java -jar target/JavaCrypt.jar -genkeys priv.key pub.key
# Generated a 3072-bit RSA key pair.
#   Private key: /path/to/priv.key  (keep this secret)
#   Public key:  /path/to/pub.key

echo "Hello World" > test.txt

java -jar target/JavaCrypt.jar -encrypt pub.key test.txt test_encrypt.txt
# Encrypted test.txt -> test_encrypt.txt (12 bytes in, 432 bytes out)

java -jar target/JavaCrypt.jar -decrypt priv.key test_encrypt.txt test_decrypt.txt
# Decrypted test_encrypt.txt -> test_decrypt.txt (432 bytes in, 12 bytes out)

cat test_decrypt.txt
# Hello World
```

## How it works

- A new random AES-256 key is made for every file and the file is encrypted with it in chunks of 64 KiB using AES-GCM. The AES key is then encrypted with your public RSA key, so only the private key can open the file.
- Every chunk is authenticated together with its position and the header, so a file that is cut short, extended, reordered or changed is rejected. A failed decryption leaves no output file.
- Keys are standard PEM files. Everything comes from the Java standard library and the program has no dependencies.

The exact format is in [docs/FORMAT.md](docs/FORMAT.md) and the structure of the code in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). The known limits are in [SECURITY.md](SECURITY.md).

## Upgrading from version 2

Version 3 uses a new file format and new keys, and it cannot read files or keys from version 2. If you have such files, decrypt them first with [version 2.1.0](https://github.com/eskopp/JavaCrypt/releases/tag/v2.1.0), then create new keys with version 3 and encrypt again. Two more things changed: an existing output file is no longer overwritten without `-f`, and a failed command exits with code 2 instead of 0. The [changelog](CHANGELOG.md) lists everything.

From this version on, every later version will be able to decrypt files made with the formats before it.

## Tests

```bash
./mvnw verify
```

This runs all tests and writes a coverage report to `target/site/jacoco`.

## License

[MIT](LICENSE)
