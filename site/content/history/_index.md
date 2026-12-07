---
title: History
aliases:
  - /geschichte/
---

JavaCrypt began as a project in the seminar course (Seminarfach) of the Abitur. According to its author it was written in 2018 and finished by 1 April 2018. It was only published on GitHub in November 2023, so the dates in the history come from then and not from when it was written.

## Milestones

| When | What happened |
|---|---|
| 2018 | The project is written in the seminar course of the Abitur (according to the author, finished by 1 April 2018). |
| 19 November 2023 | First publication on GitHub, version 1.0.4 under the MIT license. It stays unchanged as a tag and a release. |
| July 2026 | Version 2.0: Maven instead of a Makefile, tests on Linux, Windows and macOS, GPLv3. |
| 7 December 2026 | Version 2.1: help, colours, exit codes and the MIT license again. |
| 7 December 2026 | Version 3.0: new encryption with AES-GCM and RSA-OAEP, a documented file format, PEM keys and protection against overwriting. |
| 7 December 2026 | Version 3.0.1: a fix for very large RSA keys and a more exact specification. |

The details are in the [changelog](../docs/changelog/).

## What was different before

Up to version 2 every block of a file was encrypted on its own with 1024 bit RSA, and nothing checked that a file was genuine. Keys were stored as serialized Java objects. That was a sensible start for a school project, but it was not secure. Version 3 replaces both. Files and keys from versions before 3 cannot be used with version 3, for those there is [version 2.1.0](https://github.com/eskopp/JavaCrypt/releases/tag/v2.1.0).

## The old class diagram

This diagram was in the repository until July 2026. It shows an **older state of the code** than the one published in 2023: classes and methods such as `MyUtils`, `shiftArgs`, `dumpKey` and `getHexString`, and the use of `Vector` and `Hashtable`, were no longer in the published code. It was removed because it no longer matched the code. No date can be read from the image.

<figure>
  <img src="/img/uml-fruehe-fassung.png" alt="Class diagram of an earlier version of JavaCrypt: MyCryptMain, RunnableInterface, RunnableBase, RunnableFactory, RunnableKeyValueFactory, RunGenKeys, RunEncrypt, RunDecrypt, RunCopy and MyUtils" loading="eager" decoding="async" style="width:100%;height:auto;border:1px solid #d4d4d8;border-radius:6px;">
  <figcaption>Class diagram of an earlier version, redrawn with the same content. The original image was cut off at the bottom, so the boxes whose last members were not visible end with an ellipsis.</figcaption>
</figure>
