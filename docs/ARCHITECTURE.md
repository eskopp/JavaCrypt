# Architecture

JavaCrypt is a small program with no dependencies outside the Java standard library. This page describes how the code is divided and why. The format of the encrypted files is in [FORMAT.md](FORMAT.md).

## Packages

```
javacrypt          command line   JavaCryptMain, Commands, Ansi
javacrypt.crypto   encryption     HybridCipher, InvalidFileException
javacrypt.keys     key files      PemKeys, InvalidKeyFileException
javacrypt.files    file handling  FileProcessor, ProgressInputStream
```

The command line is the only part that knows the other three. `crypto`, `keys` and `files` do not use each other, so each one can be read and tested on its own.

| Class | Task |
|---|---|
| `JavaCryptMain` | Reads the arguments and the options `-f`, `-h` and `--version`, runs the command from a plain list, prints the help and turns an exception into a message and the exit code (0 success, 1 wrong usage, 2 the command failed). |
| `Commands` | The four commands. Each reads its arguments, calls the other packages and prints one result line. Shows the progress for large files. |
| `Ansi` | Colours and the check whether the output is a terminal. |
| `HybridCipher` | Encrypts and decrypts a stream in the format of [FORMAT.md](FORMAT.md). It knows nothing about files or key files. |
| `PemKeys` | Creates RSA key pairs and reads and writes them as PEM. Creates the private key file so that only its owner can read it. |
| `FileProcessor` | Runs an operation from one file to another through a temporary file, so a failed run leaves no partial file. Decides when an existing file may be replaced. |
| `ProgressInputStream` | Counts what has been read and reports each whole percent. |

## How a command runs

Encrypting a file goes through these steps:

1. `JavaCryptMain` finds the command and removes `-f` from the arguments.
2. `Commands.encrypt` reads the public key with `PemKeys`.
3. `FileProcessor` opens the input, checks the output, creates a temporary file next to it and calls the operation.
4. The operation is `HybridCipher.encrypt`. It reads the input chunk by chunk and writes the encrypted chunks, so memory use does not depend on the size of the file.
5. After the last chunk `FileProcessor` moves the temporary file to the output. On any error the temporary file is removed and the output is left as it was.

Decrypting works the same way with `HybridCipher.decrypt`. Copying uses the same file handling with a plain copy as the operation.

## Decisions

- **Only the standard library.** AES-GCM, RSA-OAEP, key encoding and Base64 are all part of Java, so there is nothing to install and nothing to keep up to date. No cryptographic algorithm is implemented in this project.
- **Streams and chunks.** Java releases decrypted data of GCM only after the whole message is checked. A single message for the whole file would need the file in memory, so the format uses chunks.
- **A failure never leaves a result.** Every run writes to a temporary file first. A decrypted file appears only after its last chunk was checked.
- **Errors are exceptions.** The lower layers throw, and only `JavaCryptMain` prints a message and picks the exit code.
- **A plain list of commands.** The earlier versions created the commands from class names with reflection. A list in `JavaCryptMain` does the same and can be followed in the editor.

## Tests

The tests are in `src/test` and run with `./mvnw verify`. They are organised like the code: `HybridCipherTest` for the format, `PemKeysTest`, `FileProcessorTest` and `ProgressInputStreamTest` for the other packages, and `MainTest` for the whole program through the command line, including error cases.

`FormatCompatibilityTest` decrypts example files for every format version from `src/test/resources/compat`. This keeps the promise that later versions can read files of older ones, see [FORMAT.md](FORMAT.md).

The build runs on Linux, Windows and macOS with Java 17, 21, 25 and 27. After the tests it runs the finished jar once from the command line.
