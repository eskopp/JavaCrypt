# Security Policy

JavaCrypt is a school project from 2018 and a demo. It is **not a secure tool**, has never had an independent security audit and must not be used to protect real data.

## Known limitations

- Files are encrypted block by block directly with RSA and a key length of 1024 bits. That is too weak for real use and there is no hybrid scheme with a symmetric cipher.
- Encrypted files are not authenticated. Removing blocks from the end of a file or swapping blocks is not detected on decryption.
- Keys are stored as serialized Java objects, not in a standard format. Key files are loaded through an allowlist of key classes, but the format stays non-standard.
- Private key files are not encrypted with a passphrase and no file permissions are set when they are written.

## Supported versions

Only the latest release and the `main` branch are maintained.

## Reporting a vulnerability

Please report problems privately through [GitHub's private vulnerability reporting](https://github.com/eskopp/JavaCrypt/security/advisories/new) and do not open a public issue. This is a hobby project, so I answer as time allows and cannot promise a response time.
