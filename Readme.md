# JavaCrypt

[![Test](https://github.com/eskopp/JavaCrypt/actions/workflows/test.yml/badge.svg)](https://github.com/eskopp/JavaCrypt/actions/workflows/test.yml)
[![codecov](https://codecov.io/gh/eskopp/JavaCrypt/graph/badge.svg)](https://codecov.io/gh/eskopp/JavaCrypt)

A small command-line tool for file encryption with AES-256-GCM and RSA-3072, decryption, key generation, and plain file copying.

> [!NOTE]
> JavaCrypt is my project for the seminar course (Seminarfach) of the Abitur. I wrote it in 2018 and finished it by 1 April 2018. I only put it on GitHub in November 2023, so the dates in the history are from then. [v1.0.4](https://github.com/eskopp/JavaCrypt/releases/tag/v1.0.4) (commit [`c9121e8`](https://github.com/eskopp/JavaCrypt/commit/c9121e8198add0c8276bff824c596c7627b6a32d), 19 November 2023) is the first release and the state of the project when I uploaded it. Everything after that is just bugfixes and small adjustments.

> [!WARNING]
> JavaCrypt is a demo, not a secure tool. It is a school project from 2018 and is not meant for production or for protecting real data. It uses AES-256-GCM and RSA from the Java standard library, but it has never been audited and the private key is not protected by a passphrase. I extend the project when I have time.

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

This produces `JavaCrypt.jar` in the project folder. Use it like the Maven build, with `java -jar JavaCrypt.jar` instead of `java -jar target/JavaCrypt.jar`.

## Usage

```
java -jar target/JavaCrypt.jar -genkeys [priv_keyfile] [pub_keyfile]
java -jar target/JavaCrypt.jar -encrypt [pub_keyfile] [ifile] [ofile]
java -jar target/JavaCrypt.jar -decrypt [priv_keyfile] [ifile] [ofile]
java -jar target/JavaCrypt.jar -copy [ifile] [ofile]
java -jar target/JavaCrypt.jar -h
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

## License

[MIT](LICENSE)
