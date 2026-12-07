# Compatibility files

One folder for every version of the encrypted file format, for example `v1` for format version 1. Each folder holds:

- `public.pem` and `private.pkcs8.b64`: a key pair made only for this test. **It protects nothing and must never be used for real data.** The private key is plain Base64 of the PKCS#8 bytes without the PEM lines, so scanners for leaked secrets do not report this test key. The test adds what is needed when it reads the key.
- `<name>.jcrypt`: a file encrypted in that format, and `<name>.plain`: the text it must decrypt to.

`FormatCompatibilityTest` decrypts every file of every folder. This is how the promise in `docs/FORMAT.md` is kept: every later version of JavaCrypt can still decrypt files of all earlier format versions. The test also fails if the format version in the code is raised and no folder for the new version exists.

Never change or remove files of an old version. When the format changes, add a new folder with the same cases and keep the old ones.
