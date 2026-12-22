---
title: JavaCrypt
layout: hextra-home
---

{{< hextra/hero-badge link="history/" >}}
  <span>A school project from 2018, rebuilt</span>
  {{< icon name="arrow-circle-right" attributes="height=14" >}}
{{< /hextra/hero-badge >}}

<div class="hx:mt-6 hx:mb-6">
{{< hextra/hero-headline >}}
  Encrypt files with AES-GCM and RSA
{{< /hextra/hero-headline >}}
</div>

<div class="hx:mb-12">
{{< hextra/hero-subtitle >}}
  JavaCrypt is a small command-line program in Java with no dependencies.&nbsp;<br class="hx:sm:block hx:hidden" />A demo from a school seminar course, not an audited security tool.
{{< /hextra/hero-subtitle >}}
</div>

<div class="hx:mb-6">
{{< hextra/hero-button text="Read the documentation" link="docs/" >}}
{{< hextra/hero-button text="View the slides" link="/slides/" style="background:transparent;color:inherit;border:1px solid currentColor;" >}}
{{< hextra/hero-button text="Download JavaCrypt" link="https://github.com/eskopp/JavaCrypt/releases/latest" style="background:transparent;color:inherit;border:1px solid currentColor;" >}}
{{< hextra/hero-button text="Download the slides (PDF)" link="/pdf/javacrypt.pdf" style="background:transparent;color:inherit;border:1px solid currentColor;" >}}
</div>

<div class="hx:mt-6"></div>

{{< hextra/feature-grid >}}
  {{< hextra/feature-card
    title="Hybrid encryption"
    subtitle="Every file gets a new random AES-256 key. RSA-OAEP wraps it with the public key, and AES-GCM encrypts the data in chunks of 64 KiB."
    link="docs/format/"
  >}}
  {{< hextra/feature-card
    title="Tampering is detected"
    subtitle="Files that are cut short, extended, reordered or changed are rejected. A failed run never leaves a partial output file."
    link="docs/format/"
  >}}
  {{< hextra/feature-card
    title="Open file format"
    subtitle="The format is described exactly enough to build a second implementation from it. Example files serve as test data."
    link="docs/format/"
  >}}
  {{< hextra/feature-card
    title="No dependencies"
    subtitle="Everything comes from the Java standard library. Build it with Maven or with the JDK alone, from Java 17."
    link="docs/usage/"
  >}}
  {{< hextra/feature-card
    title="Keys as PEM"
    subtitle="Key pairs are standard PEM files (PKCS#8 and X.509), so other tools such as openssl can read them."
    link="docs/usage/"
  >}}
  {{< hextra/feature-card
    title="Older files stay readable"
    subtitle="Every future version is meant to decrypt files of all earlier formats. Fixed test files check this on every build."
    link="docs/architecture/"
  >}}
{{< /hextra/feature-grid >}}

<h2 id="quick-start" style="font-size:1.875rem;line-height:2.25rem;font-weight:700;margin:3.5rem 0 1.5rem;">Quick start</h2>

```bash
java -jar JavaCrypt-jdk21.jar -genkeys priv.key pub.key
java -jar JavaCrypt-jdk21.jar -encrypt pub.key secret.txt secret.enc
java -jar JavaCrypt-jdk21.jar -decrypt priv.key secret.enc decrypted.txt
```

Take the jar for your Java version from the [releases page](https://github.com/eskopp/JavaCrypt/releases/latest), the commands use the one for Java 21. All commands, options and examples are in the [usage guide](docs/usage/).

{{< callout type="warning" >}}
JavaCrypt is a demo and nobody independent has audited it. It is not meant to protect real data. The known limits are listed under [Security](docs/security/).
{{< /callout >}}
