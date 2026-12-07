# Encrypted file format

This document specifies the format of files written by JavaCrypt 3.0 and later. It is the reference for the code and the tests. JavaCrypt is a demo and has not been audited, see [SECURITY.md](../SECURITY.md).

The **format version** is a number of its own and is independent of the version of the program. Only an incompatible change of the format raises it.

## Overview

A file is encrypted with a new random AES-256 key. That key is encrypted with the public RSA key of the recipient. The data is cut into chunks and every chunk is encrypted and authenticated with AES-256-GCM, so memory use does not depend on the file size.

```
header | chunk 0 | chunk 1 | ... | last chunk
```

All numbers are unsigned and big-endian.

## Header

| Field | Size | Content |
|---|---|---|
| magic | 6 bytes | the ASCII text `JCRYPT` |
| format version | 1 byte | `1` |
| chunk size | 4 bytes | length of the plaintext of a full chunk in bytes, a writer uses 65536 |
| wrapped key length | 2 bytes | length `L` of the next field |
| wrapped key | `L` bytes | the 32 bytes of the AES key, encrypted with RSA-OAEP, so the input of the RSA operation is exactly these 32 bytes |
| nonce prefix | 7 bytes | random, new for every file |

The wrapped key is RSA-OAEP with SHA-256 as hash and as MGF1 hash and an empty label. Its length is the length of the RSA modulus in bytes, rounded up: for a modulus of `n` bits that is the smallest whole number of bytes that holds `n` bits, so 384 bytes for 3072 bits and 385 bytes for 3073 bits. The header has 20 + `L` bytes, 404 for a 3072 bit key.

## Chunks

The plaintext is split into chunks of the chunk size. Every chunk except the last has exactly that size. The last chunk has between 0 and the chunk size bytes. If the length of the plaintext is a multiple of the chunk size, the last chunk is a full chunk and no empty chunk follows. An empty file has one last chunk without plaintext. An empty last chunk is only valid as the first and only chunk, so it never follows another chunk.

Each chunk is encrypted with AES-256-GCM, a 128 bit tag and these inputs:

- **key:** the AES key from the header.
- **nonce, 12 bytes:** the nonce prefix, then the index of the chunk as 4 bytes, big-endian (the first chunk has index 0), then one byte that is `1` for the last chunk and `0` for every other chunk.
- **associated data:** all bytes of the header, from the magic up to and including the nonce prefix.

A stored chunk is the ciphertext followed by the 16 byte tag, so a full chunk takes the chunk size plus 16 bytes.

A reader finds the last chunk by looking for the end of the file after the chunk. A chunk that is followed by more data is decrypted as not last, the chunk at the end of the file as last. A short read from a stream does not mean the end of the file: a reader collects bytes until it has a complete stored chunk or the end of the file is reached.

Examples of the nonce, with the nonce prefix `01 02 03 04 05 06 07`:

| Index | Last | Nonce |
|---|---|---|
| 0 | no | `01020304050607 00000000 00` |
| 1 | no | `01020304050607 00000001 00` |
| 258 | yes | `01020304050607 00000102 01` |
| 2147483648 | no | `01020304050607 80000000 00` |
| 4294967295 | yes | `01020304050607 ffffffff 01` |

## What this gives

- **Truncation, extension and reordering are detected.** Cutting the file at a chunk border makes the new final chunk fail, because it was written as not last. Data appended after the end makes the old final chunk fail for the same reason. Moving chunks changes their index in the nonce.
- **Header changes are detected.** The header is authenticated with every chunk.
- **Nothing is released before the check.** The decrypted data is written to a temporary file next to the target. It is moved into place only after the last chunk was checked successfully, and removed on any error. The temporary file is created so that only its owner can read it, where the system supports that (permissions `600` on Linux and macOS, on Windows the permissions of the directory apply).
- **Large files work.** Memory use is one chunk. The index has 32 bits, so a file can have at most 2^32 chunks and a writer stops with an error before it would exceed that.
- **The limits of GCM are kept.** SP 800-38D of NIST limits one AES-GCM message to 2^39 - 256 bits (about 64 GiB) and the number of messages per key to 2^32 if the nonces are random. A chunk is at most 1 MiB, far below the first limit. A file has at most 2^32 chunks, so even the stricter rule for random nonces holds, and a new key is made for every file. The largest file is 2^32 chunks of 64 KiB, which is 256 TiB.

## What this does not give

- The length of the file is visible, and the length of the plaintext can be derived from it.
- No file name or time is stored.
- There is no signature. Anyone who has the public key can create a valid file, so the format does not show who wrote it.
- The private key is not protected by a passphrase in this version.

## Keys

- **Private key:** PEM with the label `PRIVATE KEY`, content PKCS#8 (RFC 5958), not encrypted. JavaCrypt creates the file so that only its owner can read it, where the system supports that (permissions `600` on Linux and macOS). On Windows the permissions of the directory apply, so the file should be put in a protected place.
- **Public key:** PEM with the label `PUBLIC KEY`, content X.509 SubjectPublicKeyInfo (RFC 5280).
- PEM follows RFC 7468 with Base64 lines of 64 characters. `openssl` can read both files.
- The key algorithm is RSA. JavaCrypt generates 3072 bit keys. A writer refuses to encrypt for a key shorter than 3072 bits or longer than 8192 bits, because a reader accepts a wrapped key of at most 1024 bytes.

## Rules for a reader

A reader checks the header before it reads data and reports a clear error without creating the output file:

- Wrong magic: the file is not a JavaCrypt file.
- A format version above the highest one it knows: the file was written by a newer JavaCrypt, and the error names the version. Version 0 is never used and is rejected as unsupported.
- A chunk size below 1 or above 1048576, or a wrapped key length of 0 or above 1024: the header is invalid. This keeps a damaged header from allocating a huge buffer.
- A wrapped key length that is not the length of the modulus of the private key: the key does not match the file, or the file is damaged. The length of a wrapped key is always the length of the RSA modulus.
- A file that ends inside the header, or inside a chunk shorter than a tag: the file is truncated.
- An empty last chunk that follows another chunk: the file is invalid.
- A chunk whose tag does not match: the file is damaged or the key is wrong. These two cases cannot be told apart.
- A wrapped key that cannot be decrypted: the key does not match the file, or the file is damaged. These two cases cannot be told apart either.

## Example files for other implementations

The folder `src/test/resources/compat/v1` holds files encrypted in this format together with the text each one must give, and the private key as PKCS#8 in Base64 without the PEM lines. They cover an empty file, a short text, a last chunk that is partial and a last chunk that is full. An implementation that decrypts all of them, and writes files that JavaCrypt decrypts, follows this specification. The files were also decrypted with a short program that uses only the JDK and the wording of this document, without any JavaCrypt class.

## Compatibility

Every later version of JavaCrypt must be able to decrypt files of all earlier format versions. This is a promise to users and a rule for the code:

- The reader for a format version is never removed, only added.
- A writer always writes the newest format.
- The repository keeps encrypted example files for every format version, together with a key made only for tests, in `src/test/resources/compat`, and the tests decrypt all of them. A change that breaks an old format fails the build, and so does raising the format version without adding example files for it.

Versions before 3.0 of the program used a different, unauthenticated format with serialized Java keys. It is not supported, because no such files are in use.
