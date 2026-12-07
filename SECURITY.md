# Security Policy

JavaCrypt is a school project from 2018 and a demo. It is **not a secure tool**, has never had an independent security audit and must not be used to protect real data.

## Known limitations

- The construction is my own design. It uses only the Java standard library (AES-256-GCM, RSA-OAEP with SHA-256, RSA-3072) and is described in [docs/FORMAT.md](docs/FORMAT.md), but nobody else has reviewed it.
- Private keys are not protected by a passphrase. The file can only be read by its owner on Linux and macOS, on Windows the permissions of the directory apply.
- There is no signature. Anyone who has the public key can create a valid encrypted file, so the format does not show who wrote it.
- The size of an encrypted file shows the approximate size of the plaintext.
- Versions before 3.0 encrypted block by block with 1024-bit RSA and did not authenticate the file. Their files and keys cannot be used with this version, see the [changelog](CHANGELOG.md).

## Supported versions

Only the latest release and the `main` branch are maintained.

## Reporting a vulnerability

Please report problems privately through [GitHub's private vulnerability reporting](https://github.com/eskopp/JavaCrypt/security/advisories/new) and do not open a public issue. This is a hobby project, so I answer as time allows and cannot promise a response time.
